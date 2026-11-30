package informe;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSerializer;
import com.google.gson.reflect.TypeToken;

import paciente.ServicioNoDisponibleException;
import paciente.Usuario;

/**
 * CU15 - Cliente HTTP de la creacion de informes. Usa JSON (D-022) y las rutas de D-050:
 * GET /informes/pendientes y POST /informes.
 */
public class InformesServiceHttp implements InformesService {

    private static final Gson GSON = new GsonBuilder()
            .registerTypeAdapter(LocalDateTime.class,
                    (JsonSerializer<LocalDateTime>)
                    (fecha, tipo, contexto) -> new JsonPrimitive(fecha.toString()))
            .registerTypeAdapter(LocalDateTime.class,
                    (JsonDeserializer<LocalDateTime>)
                    (json, tipo, contexto) -> LocalDateTime.parse(json.getAsString()))
            .create();

    private static final String RUTA = "/informes";

    private final HttpClient http;
    private final String urlBase;

    public InformesServiceHttp(String urlBase) {
        if (urlBase == null || urlBase.isBlank()) {
            throw new IllegalArgumentException("La dirección del servidor es obligatoria");
        }
        String direccion = urlBase.trim();
        this.urlBase = direccion.endsWith("/")
                ? direccion.substring(0, direccion.length() - 1)
                : direccion;
        this.http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    @Override
    public List<SolicitudPendienteInforme> consultarPendientes(Usuario solicitante) {
        HttpResponse<String> respuesta = enviar(peticion(solicitante, RUTA + "/pendientes").GET().build());
        comprobarRespuesta(respuesta, 200);
        try {
            List<SolicitudPendienteInforme> lista = GSON.fromJson(respuesta.body(),
                    new TypeToken<List<SolicitudPendienteInforme>>() { }.getType());
            if (lista == null || lista.contains(null)) {
                throw new IllegalStateException("Listado incompleto");
            }
            return List.copyOf(lista);
        } catch (RuntimeException e) {
            throw new ServicioNoDisponibleException("La lista de pruebas pendientes de informe no es válida", e);
        }
    }

    @Override
    public InformePrueba crear(Usuario solicitante, DatosCreacionInforme datos) {
        if (datos == null) {
            throw new IllegalArgumentException("Faltan los datos del informe");
        }
        HttpResponse<String> respuesta = enviar(peticion(solicitante, RUTA)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(GSON.toJson(datos)))
                .build());
        comprobarRespuesta(respuesta, 201);
        try {
            InformePrueba informe = GSON.fromJson(respuesta.body(), InformePrueba.class);
            if (informe == null || informe.id() <= 0) {
                throw new IllegalStateException("Respuesta incompleta");
            }
            return informe;
        } catch (RuntimeException e) {
            throw new ServicioNoDisponibleException("La respuesta de la creación del informe no es válida", e);
        }
    }

    // ---- Utilidades ----

    private HttpRequest.Builder peticion(Usuario solicitante, String ruta) {
        if (solicitante == null || solicitante.nombre() == null
                || solicitante.nombre().isBlank() || solicitante.rol() == null) {
            throw new IllegalArgumentException("El usuario no es válido");
        }
        return HttpRequest.newBuilder(URI.create(urlBase + ruta))
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json")
                .header("X-Usuario", solicitante.nombre())
                .header("X-Rol", solicitante.rol().name());
    }

    private HttpResponse<String> enviar(HttpRequest peticion) {
        try {
            return http.send(peticion, HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new ServicioNoDisponibleException("No se pudo conectar con el servidor", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ServicioNoDisponibleException("La petición fue interrumpida", e);
        }
    }

    //Traduce los codigos de error de D-050 a excepciones con un mensaje para la pantalla
    private static void comprobarRespuesta(HttpResponse<String> respuesta, int esperado) {
        int codigo = respuesta.statusCode();
        if (codigo == esperado) {
            return;
        }
        switch (codigo) {
            case 400 -> throw new IllegalArgumentException(
                    "Los datos del informe no son válidos.");
            case 403 -> throw new SecurityException(
                    "No tienes permiso para crear informes.");
            case 404 -> throw new NoSuchElementException(
                    "No se ha encontrado la solicitud de prueba.");
            case 409 -> throw new IllegalStateException(
                    "La prueba no está realizada o ya tiene un informe.");
            default -> throw new ServicioNoDisponibleException(
                    "No se pudo completar la operación. Error HTTP: " + codigo);
        }
    }
}
