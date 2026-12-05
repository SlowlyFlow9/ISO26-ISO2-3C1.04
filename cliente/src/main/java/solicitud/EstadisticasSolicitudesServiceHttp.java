package solicitud;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import paciente.Rol;
import paciente.ServicioNoDisponibleException;
import paciente.SinPermisoException;
import paciente.Usuario;

/** Comunicación HTTP con las estadísticas de solicitudes de CU21 (D-061). */
public class EstadisticasSolicitudesServiceHttp
        implements EstadisticasSolicitudesService {

    private static final String RUTA = "/estadisticas/solicitudes";
    private static final Gson GSON = new Gson();

    private final String urlBase;
    private final HttpClient http;

    public EstadisticasSolicitudesServiceHttp(String urlBase) {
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
    public EstadisticasSolicitudes consultar(
            Usuario usuario,
            LocalDate desde,
            LocalDate hasta) throws SinPermisoException {
        ValidadorEstadisticasSolicitudes.comprobarPermiso(usuario);
        ValidadorEstadisticasSolicitudes.validarPeriodo(desde, hasta);

        String ruta = RUTA;
        if (desde != null) {
            ruta += "?desde=" + desde + "&hasta=" + hasta;
        }

        HttpRequest peticion = HttpRequest.newBuilder()
                .uri(URI.create(urlBase + ruta))
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json")
                .header("X-Usuario", usuario.nombre())
                .header("X-Rol", Rol.MEDICO.name())
                .header("X-Medico-Id", usuario.medicoId().toString())
                .GET()
                .build();

        HttpResponse<String> respuesta;
        try {
            respuesta = http.send(
                    peticion, HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new ServicioNoDisponibleException(
                    "No se pudo conectar con el servidor", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ServicioNoDisponibleException(
                    "La petición fue interrumpida", e);
        }

        if (respuesta.statusCode() != 200) {
            lanzarError(respuesta);
        }
        return leerEstadisticas(respuesta.body());
    }

    private static void lanzarError(HttpResponse<String> respuesta)
            throws SinPermisoException {
        int codigo = respuesta.statusCode();
        String mensaje = mensajeError(respuesta.body(), codigo);
        if (codigo == 400) {
            throw new IllegalArgumentException(mensaje);
        }
        if (codigo == 403) {
            throw new SinPermisoException(mensaje);
        }
        throw new ServicioNoDisponibleException(
                "Error del servidor: " + codigo + " (" + mensaje + ")");
    }

    private static String mensajeError(String cuerpo, int codigo) {
        try {
            var json = JsonParser.parseString(cuerpo).getAsJsonObject();
            if (json.has("mensaje") && !json.get("mensaje").isJsonNull()) {
                return json.get("mensaje").getAsString();
            }
        } catch (JsonParseException | IllegalStateException e) {
            return "Error HTTP " + codigo;
        }
        return "Error HTTP " + codigo;
    }

    private static EstadisticasSolicitudes leerEstadisticas(String cuerpo) {
        try {
            EstadisticasSolicitudes resultado =
                    GSON.fromJson(cuerpo, EstadisticasSolicitudes.class);
            validarRespuesta(resultado);
            return resultado;
        } catch (RuntimeException e) {
            throw new ServicioNoDisponibleException(
                    "Las estadísticas recibidas no son válidas", e);
        }
    }

    private static void validarRespuesta(
            EstadisticasSolicitudes resultado) {
        if (resultado == null || resultado.totalSolicitudes() < 0) {
            throw new JsonParseException(
                    "El total de solicitudes no es válido");
        }

        long estados = 0;
        Set<EstadoSolicitud> estadosUnicos = new HashSet<>();
        for (EstadisticasSolicitudes.ConteoEstado conteo
                : resultado.porEstado()) {
            if (conteo.estado() == null
                    || conteo.cantidad() <= 0
                    || !estadosUnicos.add(conteo.estado())) {
                throw new JsonParseException(
                        "El desglose por estado no es válido");
            }
            estados = Math.addExact(estados, conteo.cantidad());
        }

        long tipos = 0;
        Set<Long> tiposUnicos = new HashSet<>();
        for (EstadisticasSolicitudes.ConteoTipoPrueba conteo
                : resultado.porTipoPrueba()) {
            if (conteo.tipoPruebaId() <= 0
                    || conteo.cantidad() <= 0
                    || !tiposUnicos.add(conteo.tipoPruebaId())) {
                throw new JsonParseException(
                        "El desglose por tipo de prueba no es válido");
            }
            tipos = Math.addExact(tipos, conteo.cantidad());
        }

        long prioridades = 0;
        Set<Prioridad> prioridadesUnicas = new HashSet<>();
        for (EstadisticasSolicitudes.ConteoPrioridad conteo
                : resultado.porPrioridad()) {
            if (conteo.prioridad() == null
                    || conteo.cantidad() <= 0
                    || !prioridadesUnicas.add(conteo.prioridad())) {
                throw new JsonParseException(
                        "El desglose por prioridad no es válido");
            }
            prioridades = Math.addExact(prioridades, conteo.cantidad());
        }

        if (estados != resultado.totalSolicitudes()
                || tipos != resultado.totalSolicitudes()
                || prioridades != resultado.totalSolicitudes()) {
            throw new JsonParseException(
                    "Los desgloses no coinciden con el total");
        }
    }
}
