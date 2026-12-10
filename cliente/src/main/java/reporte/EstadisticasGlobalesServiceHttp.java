package reporte;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import paciente.ServicioNoDisponibleException;
import paciente.SinPermisoException;
import paciente.Usuario;

/** Comunicación HTTP con el servidor del CU43. */
public class EstadisticasGlobalesServiceHttp
        implements EstadisticasGlobalesService {

    private static final String RUTA =
            "/estadisticas/globales";

    private static final Gson GSON = new Gson();

    private static final String[] CAMPOS = {
        "totalPacientes",
        "pacientesActivos",
        "pacientesInactivos",
        "totalSolicitudes",
        "solicitudesPendientes",
        "solicitudesCitadas",
        "solicitudesRealizadas",
        "solicitudesAnuladas",
        "totalCitas",
        "citasProgramadas",
        "citasConfirmadas",
        "citasCanceladas",
        "citasRealizadas"
    };

    private final String urlBase;

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    public EstadisticasGlobalesServiceHttp(String urlBase) {

        if (urlBase == null || urlBase.isBlank()) {
            throw new IllegalArgumentException(
                    "La dirección del servidor es obligatoria");
        }

        String direccion = urlBase.trim();

        this.urlBase = direccion.endsWith("/")
                ? direccion.substring(0, direccion.length() - 1)
                : direccion;
    }

    @Override
    public EstadisticasGlobales generarEstadisticasGlobales(
            Usuario usuario) throws SinPermisoException {

        ValidadorEstadisticasGlobales.comprobarPermiso(usuario);

        try {

            HttpRequest peticion = HttpRequest.newBuilder()
                    .uri(URI.create(urlBase + RUTA))
                    .timeout(Duration.ofSeconds(10))
                    .header("Accept", "application/json")
                    .header("X-Usuario", usuario.nombre())
                    .header("X-Rol", usuario.rol().name())
                    .GET()
                    .build();

            HttpResponse<String> respuesta = http.send(
                    peticion,
                    HttpResponse.BodyHandlers.ofString());

            comprobarRespuesta(respuesta);

            return leerEstadisticas(respuesta.body());

        } catch (IOException e) {

            throw new ServicioNoDisponibleException(
                    "No se pudo conectar con el servidor", e);

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            throw new ServicioNoDisponibleException(
                    "La petición fue interrumpida", e);
        }
    }

    private static void comprobarRespuesta(
            HttpResponse<String> respuesta)
            throws SinPermisoException {

        if (respuesta.statusCode() == 200) {
            return;
        }

        String mensaje = mensajeError(respuesta);

        if (respuesta.statusCode() == 403) {
            throw new SinPermisoException(mensaje);
        }

        if (respuesta.statusCode() == 400) {
            throw new IllegalArgumentException(mensaje);
        }

        throw new ServicioNoDisponibleException(mensaje);
    }

    private static EstadisticasGlobales leerEstadisticas(
            String cuerpo) {

        try {

            JsonObject json = JsonParser.parseString(cuerpo)
                    .getAsJsonObject();

            for (String campo : CAMPOS) {

                if (!json.has(campo)
                        || !json.get(campo).isJsonPrimitive()
                        || !json.get(campo)
                                .getAsJsonPrimitive().isNumber()) {

                    throw new JsonParseException(
                            "Campo inválido: " + campo);
                }

                long valor = json.get(campo)
                        .getAsBigDecimal().longValueExact();

                if (valor < 0) {

                    throw new JsonParseException(
                            "Valor negativo: " + campo);
                }
            }

            EstadisticasGlobales estadisticas =
                    GSON.fromJson(
                            json,
                            EstadisticasGlobales.class);

            validarTotales(estadisticas);

            return estadisticas;

        } catch (RuntimeException e) {

            throw new ServicioNoDisponibleException(
                    "Las estadísticas recibidas no son válidas",
                    e);
        }
    }

    private static void validarTotales(
            EstadisticasGlobales datos) {

        long pacientes = Math.addExact(
                datos.pacientesActivos(),
                datos.pacientesInactivos());

        long solicitudes = Math.addExact(
                Math.addExact(
                        datos.solicitudesPendientes(),
                        datos.solicitudesCitadas()),
                Math.addExact(
                        datos.solicitudesRealizadas(),
                        datos.solicitudesAnuladas()));

        long citas = Math.addExact(
                Math.addExact(
                        datos.citasProgramadas(),
                        datos.citasConfirmadas()),
                Math.addExact(
                        datos.citasCanceladas(),
                        datos.citasRealizadas()));

        if (pacientes != datos.totalPacientes()
                || solicitudes != datos.totalSolicitudes()
                || citas != datos.totalCitas()) {

            throw new JsonParseException(
                    "Los totales no coinciden con los indicadores");
        }
    }

    private static String mensajeError(
            HttpResponse<String> respuesta) {

        try {

            JsonObject json = JsonParser.parseString(
                    respuesta.body()).getAsJsonObject();

            if (json.has("mensaje")
                    && !json.get("mensaje").isJsonNull()) {

                return json.get("mensaje").getAsString();
            }

        } catch (RuntimeException e) {

            return "Error HTTP " + respuesta.statusCode();
        }

        return "Error HTTP " + respuesta.statusCode();
    }
}