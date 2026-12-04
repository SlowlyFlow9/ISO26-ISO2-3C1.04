package reporte;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import paciente.ServicioNoDisponibleException;
import paciente.SinPermisoException;
import paciente.Usuario;

/** Comunicación HTTP con el servidor de CU44. */
public class ReportesUsoServiceHttp
        implements ReportesUsoService {

    private static final Gson GSON = new Gson();

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    private final String urlBase;

    public ReportesUsoServiceHttp(String urlBase) {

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
    public ReporteUso generar(
            Usuario usuario,
            LocalDate desde,
            LocalDate hasta)
            throws SinPermisoException {

        ValidadorReporteUso.comprobarPermiso(usuario);
        ValidadorReporteUso.validarPeriodo(desde, hasta);

        String ruta = "/reportes/uso?desde=" + desde
                + "&hasta=" + hasta;

        HttpRequest peticion = HttpRequest.newBuilder(
                URI.create(urlBase + ruta))
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json")
                .header("X-Usuario", usuario.nombre())
                .header("X-Rol", usuario.rol().name())
                .GET()
                .build();

        try {

            HttpResponse<String> respuesta = http.send(
                    peticion,
                    HttpResponse.BodyHandlers.ofString());

            comprobarRespuesta(respuesta);

            return leerReporte(
                    respuesta.body(), desde, hasta);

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

        int codigo = respuesta.statusCode();

        if (codigo == 200) {
            return;
        }

        String mensaje = mensajeError(respuesta);

        switch (codigo) {

            case 400:
                throw new IllegalArgumentException(mensaje);

            case 403:
                throw new SinPermisoException(mensaje);

            default:
                throw new ServicioNoDisponibleException(mensaje);
        }
    }

    private static String mensajeError(
            HttpResponse<String> respuesta) {

        try {

            var json = JsonParser.parseString(
                    respuesta.body()).getAsJsonObject();

            if (json.has("mensaje")
                    && !json.get("mensaje").isJsonNull()) {

                return json.get("mensaje").getAsString();
            }

        } catch (RuntimeException e) {
            // Si no hay mensaje JSON, se usa el código HTTP.
        }

        return "Error HTTP " + respuesta.statusCode();
    }

    private static ReporteUso leerReporte(
            String cuerpo,
            LocalDate desde,
            LocalDate hasta) {

        try {

            ReporteUso reporte = GSON.fromJson(
                    cuerpo, ReporteUso.class);

            if (reporte == null
                    || !desde.toString().equals(reporte.desde())
                    || !hasta.toString().equals(reporte.hasta())) {

                throw new JsonParseException(
                        "El periodo recibido no es válido");
            }

            long solicitudes = 0;
            long anulaciones = 0;
            long informes = 0;

            for (ActividadDiaria dia : reporte.detalle()) {

                LocalDate fecha = LocalDate.parse(dia.fecha());

                if (fecha.isBefore(desde)
                        || fecha.isAfter(hasta)
                        || dia.solicitudes() < 0
                        || dia.anulaciones() < 0
                        || dia.informes() < 0) {

                    throw new JsonParseException(
                            "El detalle recibido no es válido");
                }

                solicitudes += dia.solicitudes();
                anulaciones += dia.anulaciones();
                informes += dia.informes();
            }

            if (solicitudes != reporte.solicitudes()
                    || anulaciones != reporte.anulaciones()
                    || informes != reporte.informes()) {

                throw new JsonParseException(
                        "Los totales del reporte no coinciden");
            }

            return reporte;

        } catch (RuntimeException e) {

            throw new ServicioNoDisponibleException(
                    "El reporte recibido no es válido", e);
        }
    }
}