package auditoria;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;

import paciente.Rol;
import paciente.ServicioNoDisponibleException;
import paciente.SinPermisoException;
import paciente.Usuario;

/** Comunicación HTTP con el servicio de auditoría de CU41. */
public class AuditoriaAccesosServiceHttp
        implements AuditoriaAccesosService {

    private static final String RUTA = "/auditoria/accesos";

    private static final Gson GSON = new GsonBuilder()
            .registerTypeAdapter(
                    LocalDateTime.class,
                    (JsonDeserializer<LocalDateTime>)
                    (json, tipo, contexto) ->
                            LocalDateTime.parse(json.getAsString()))
            .create();

    private final String urlBase;
    private final HttpClient http;

    public AuditoriaAccesosServiceHttp(String urlBase) {
        if (urlBase == null || urlBase.isBlank()) {
            throw new IllegalArgumentException(
                    "La dirección del servidor es obligatoria");
        }

        String direccion = urlBase.trim();
        this.urlBase = direccion.endsWith("/")
                ? direccion.substring(0, direccion.length() - 1)
                : direccion;
        http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    @Override
    public List<AccesoClinico> listarAccesos(Usuario solicitante)
            throws SinPermisoException {
        comprobarAdministrador(solicitante);

        HttpRequest peticion = HttpRequest.newBuilder(
                URI.create(urlBase + RUTA))
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json")
                .header("X-Usuario", solicitante.nombre())
                .header("X-Rol", solicitante.rol().name())
                .GET()
                .build();

        HttpResponse<String> respuesta;
        try {
            respuesta = http.send(
                    peticion,
                    HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new ServicioNoDisponibleException(
                    "No se pudo conectar con el servidor", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ServicioNoDisponibleException(
                    "La petición fue interrumpida", e);
        }

        if (respuesta.statusCode() == 403) {
            throw new SinPermisoException(
                    mensajeError(respuesta.body()));
        }
        if (respuesta.statusCode() != 200) {
            throw new ServicioNoDisponibleException(
                    "Error HTTP " + respuesta.statusCode());
        }

        try {
            List<AccesoClinico> accesos = GSON.fromJson(
                    respuesta.body(),
                    new TypeToken<List<AccesoClinico>>() { }.getType());
            if (accesos == null || accesos.contains(null)) {
                throw new IllegalArgumentException(
                        "Listado de accesos incompleto");
            }
            for (AccesoClinico acceso : accesos) {
                validar(acceso);
            }
            return List.copyOf(accesos);
        } catch (RuntimeException e) {
            throw new ServicioNoDisponibleException(
                    "La respuesta de auditoría no es válida", e);
        }
    }

    private static void comprobarAdministrador(Usuario solicitante)
            throws SinPermisoException {
        if (solicitante == null
                || solicitante.nombre() == null
                || solicitante.nombre().isBlank()
                || solicitante.rol() != Rol.ADMINISTRADOR) {
            throw new SinPermisoException(
                    "Solo el administrador puede consultar la auditoría");
        }
    }

    private static void validar(AccesoClinico acceso) {
        if (acceso.id() <= 0
                || acceso.usuario() == null
                || acceso.usuario().isBlank()
                || acceso.rol() == null
                || acceso.rol().isBlank()
                || acceso.fechaHora() == null
                || acceso.operacion() == null
                || acceso.operacion().isBlank()
                || acceso.recurso() == null
                || acceso.recurso().isBlank()
                || acceso.resultado() == null) {
            throw new IllegalArgumentException(
                    "Registro de auditoría incompleto");
        }
    }

    private static String mensajeError(String cuerpo) {
        try {
            var json = JsonParser.parseString(cuerpo).getAsJsonObject();
            if (json.has("mensaje")
                    && !json.get("mensaje").isJsonNull()) {
                return json.get("mensaje").getAsString();
            }
        } catch (RuntimeException e) {
            // La respuesta de error puede no incluir un mensaje legible.
        }
        return "No tienes permiso para consultar la auditoría";
    }
}
