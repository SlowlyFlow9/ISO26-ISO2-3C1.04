package encuesta;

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
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;

import cita.Cita;
import cita.CitaNoEncontradaException;
import cita.EstadoCita;
import paciente.Rol;
import paciente.ServicioNoDisponibleException;
import paciente.SinPermisoException;
import paciente.Usuario;

/**
 * CU08: Encuestas de satisfacción por HTTP (D-056).
 */

public class EncuestasServiceHttp implements EncuestasService {

    public static final int PUNTUACION_MINIMA = 1;
    public static final int PUNTUACION_MAXIMA = 5;
    public static final int LONGITUD_MAXIMA_COMENTARIO = 500;

    private static final Gson GSON = new GsonBuilder()
            .registerTypeAdapter(
                    LocalDateTime.class,
                    (JsonDeserializer<LocalDateTime>)
                    (json, tipo, contexto) ->
                            LocalDateTime.parse(json.getAsString()))
            .create();

    private final String urlBase;
    private final HttpClient http;

    public EncuestasServiceHttp(String urlBase) {

        if (urlBase == null || urlBase.isBlank()) {
            throw new IllegalArgumentException(
                    "La direccion del servidor es obligatoria");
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
    public List<Cita> listarPendientes(Usuario usuario)
            throws SinPermisoException {

        exigirPaciente(usuario);

        HttpResponse<String> respuesta = enviar(
                peticion(usuario, "/encuestas/pendientes").GET());

        if (respuesta.statusCode() == 403) {
            throw new SinPermisoException(
                    mensajeError(respuesta.body()));
        }

        if (respuesta.statusCode() != 200) {
            throw new ServicioNoDisponibleException(
                    "Error del servidor: " + respuesta.statusCode());
        }

        try {
            List<Cita> pendientes = GSON.fromJson(
                    respuesta.body(),
                    new TypeToken<List<Cita>>() {}.getType());

            if (pendientes == null || pendientes.contains(null)) {
                throw new IllegalArgumentException(
                        "Listado de pruebas no valido");
            }

            for (Cita cita : pendientes) {

                if (cita.getId() == null
                        || cita.getFechaHora() == null
                        || cita.getEstado() != EstadoCita.REALIZADA) {

                    throw new IllegalArgumentException(
                            "Datos de la prueba incompletos");
                }
            }

            return pendientes;

        } catch (RuntimeException e) {
            throw new ServicioNoDisponibleException(
                    "La respuesta de pruebas pendientes no es valida", e);
        }
    }

    @Override
    public EncuestaSatisfaccion responder(
            Usuario usuario,
            DatosEncuesta datos)
            throws SinPermisoException,
                   CitaNoEncontradaException,
                   CitaNoValorableException {

        exigirPaciente(usuario);
        String comentario = validar(datos);

        JsonObject cuerpo = new JsonObject();
        cuerpo.addProperty("citaId", datos.citaId());
        cuerpo.addProperty("puntuacion", datos.puntuacion());
        cuerpo.addProperty("comentario", comentario);

        HttpResponse<String> respuesta = enviar(
                peticion(usuario, "/encuestas")
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(
                                GSON.toJson(cuerpo))));

        switch (respuesta.statusCode()) {
            case 201:
                break;
            case 400:
                throw new IllegalArgumentException(
                        mensajeError(respuesta.body()));
            case 403:
                throw new SinPermisoException(
                        mensajeError(respuesta.body()));
            case 404:
                throw new CitaNoEncontradaException(
                        mensajeError(respuesta.body()));
            case 409:
                throw new CitaNoValorableException(
                        mensajeError(respuesta.body()));
            default:
                throw new ServicioNoDisponibleException(
                        "Error del servidor: " + respuesta.statusCode());
        }

        try {
            EncuestaSatisfaccion encuesta = GSON.fromJson(
                    respuesta.body(), EncuestaSatisfaccion.class);

            if (encuesta == null
                    || encuesta.id() == null
                    || encuesta.citaId() != datos.citaId()
                    || encuesta.fechaHora() == null) {

                throw new IllegalArgumentException(
                        "Datos de la encuesta incompletos");
            }

            return encuesta;

        } catch (RuntimeException e) {
            throw new ServicioNoDisponibleException(
                    "La respuesta de la encuesta no es valida", e);
        }
    }

    /**
     * D-013: el cliente comprueba el formato; el servidor, las reglas.
     * Devuelve el comentario normalizado (null si está vacío).
     */
    static String validar(DatosEncuesta datos) {

        if (datos == null) {
            throw new IllegalArgumentException(
                    "Los datos de la encuesta son obligatorios");
        }

        if (datos.citaId() == null || datos.citaId() <= 0) {
            throw new IllegalArgumentException(
                    "Selecciona una prueba realizada");
        }

        if (datos.puntuacion() == null
                || datos.puntuacion() < PUNTUACION_MINIMA
                || datos.puntuacion() > PUNTUACION_MAXIMA) {

            throw new IllegalArgumentException(
                    "La puntuacion debe estar entre "
                    + PUNTUACION_MINIMA + " y " + PUNTUACION_MAXIMA);
        }

        if (datos.comentario() == null
                || datos.comentario().isBlank()) {
            return null;
        }

        String comentario = datos.comentario().trim();

        if (comentario.length() > LONGITUD_MAXIMA_COMENTARIO) {
            throw new IllegalArgumentException(
                    "El comentario no puede superar "
                    + LONGITUD_MAXIMA_COMENTARIO + " caracteres");
        }

        return comentario;
    }

    private static void exigirPaciente(Usuario usuario)
            throws SinPermisoException {

        if (usuario == null
                || usuario.nombre() == null
                || usuario.nombre().isBlank()
                || usuario.rol() != Rol.PACIENTE) {

            throw new SinPermisoException(
                    "Solo los pacientes pueden responder encuestas");
        }
    }

    private HttpRequest.Builder peticion(Usuario usuario, String ruta) {

        return HttpRequest.newBuilder()
                .uri(URI.create(urlBase + ruta))
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json")
                .header("X-Usuario", usuario.nombre())
                .header("X-Rol", usuario.rol().name());
    }

    private HttpResponse<String> enviar(HttpRequest.Builder peticion) {

        try {
            return http.send(
                    peticion.build(),
                    HttpResponse.BodyHandlers.ofString());

        } catch (IOException e) {
            throw new ServicioNoDisponibleException(
                    "No se pudo conectar con el servidor", e);

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();

            throw new ServicioNoDisponibleException(
                    "La peticion fue interrumpida", e);
        }
    }

    private static String mensajeError(String cuerpo) {

        try {
            var json = JsonParser.parseString(cuerpo).getAsJsonObject();

            if (json.has("mensaje") && !json.get("mensaje").isJsonNull()) {
                return json.get("mensaje").getAsString();
            }

        } catch (RuntimeException e) {
            //Si no hay mensaje JSON, usamos uno general.
        }

        return "No se pudo procesar la encuesta";
    }
}
