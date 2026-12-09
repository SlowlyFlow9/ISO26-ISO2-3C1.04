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

/** Comunicación HTTP con el servicio de cancelaciones (D-067). */
public class CancelacionesServiceHttp
        implements CancelacionesService {

    private static final String RUTA =
            "/reportes/cancelaciones";

    private static final Gson GSON = new Gson();

    private final String urlBase;

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    public CancelacionesServiceHttp(String urlBase) {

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
    public InformeCancelaciones generar(
            Usuario usuario,
            LocalDate desde,
            LocalDate hasta)
            throws SinPermisoException {

        ValidadorCancelaciones.comprobarPermiso(usuario);
        ValidadorCancelaciones.validarPeriodo(desde, hasta);

        String ruta = RUTA
                + "?desde=" + desde
                + "&hasta=" + hasta;

        HttpRequest peticion = HttpRequest.newBuilder()
                .uri(URI.create(urlBase + ruta))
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

            return leerInforme(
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

        if (respuesta.statusCode() == 200) {
            return;
        }

        String mensaje = mensajeError(respuesta);

        if (respuesta.statusCode() == 400) {
            throw new IllegalArgumentException(mensaje);
        }

        if (respuesta.statusCode() == 403) {
            throw new SinPermisoException(mensaje);
        }

        throw new ServicioNoDisponibleException(mensaje);
    }

    private static InformeCancelaciones leerInforme(
            String cuerpo,
            LocalDate desde,
            LocalDate hasta) {

        try {

            var json = JsonParser.parseString(cuerpo)
                    .getAsJsonObject();

            if (!json.has("totalCancelaciones")
                    || json.get("totalCancelaciones").isJsonNull()) {

                throw new JsonParseException(
                        "Falta el total de cancelaciones");
            }

            InformeCancelaciones informe = GSON.fromJson(
                    json, InformeCancelaciones.class);

            validarRespuesta(informe, desde, hasta);

            return informe;

        } catch (RuntimeException e) {

            throw new ServicioNoDisponibleException(
                    "El informe de cancelaciones recibido no es válido",
                    e);
        }
    }

    private static void validarRespuesta(
            InformeCancelaciones informe,
            LocalDate desde,
            LocalDate hasta) {

        if (informe == null
                || !desde.toString().equals(informe.desde())
                || !hasta.toString().equals(informe.hasta())
                || informe.totalCancelaciones() < 0
                || informe.detalle() == null) {

            throw new JsonParseException(
                    "El informe recibido no es válido");
        }

        long total = 0;
        LocalDate fechaAnterior = null;

        for (InformeCancelaciones.CancelacionesDia dia
                : informe.detalle()) {

            if (dia == null || dia.cancelaciones() <= 0) {
                throw new JsonParseException(
                        "El detalle del informe no es válido");
            }

            LocalDate fecha = LocalDate.parse(dia.fecha());

            if (fecha.isBefore(desde)
                    || fecha.isAfter(hasta)) {

                throw new JsonParseException(
                        "Fecha fuera del periodo solicitado");
            }

            if (fechaAnterior != null
                    && !fecha.isAfter(fechaAnterior)) {

                throw new JsonParseException(
                        "Las fechas no están ordenadas correctamente");
            }

            total = Math.addExact(
                    total, dia.cancelaciones());

            fechaAnterior = fecha;
        }

        if (total != informe.totalCancelaciones()) {

            throw new JsonParseException(
                    "El total no coincide con el detalle");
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

            return "Error HTTP " + respuesta.statusCode();
        }

        return "Error HTTP " + respuesta.statusCode();
    }
}