package solicitud;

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

/**
 * CU09 y CU10: Consulta HTTP de las pruebas de seguimiento (GET /seguimientos, D-059)
 * y de sus revisiones (GET /seguimientos/revisiones, D-060).
 */

public class SeguimientosServiceHttp implements SeguimientosService {

    private static final Gson GSON = new GsonBuilder()
            .registerTypeAdapter(
                    LocalDateTime.class,
                    (JsonDeserializer<LocalDateTime>)
                    (json, tipo, contexto) ->
                            LocalDateTime.parse(json.getAsString()))
            .create();

    private final String urlBase;
    private final HttpClient http;

    public SeguimientosServiceHttp(String urlBase) {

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
    public List<SolicitudPrueba> listarMisSeguimientos(Usuario usuario)
            throws SinPermisoException {

        String cuerpo = obtener(usuario, "/seguimientos");

        try {
            List<SolicitudPrueba> seguimientos = GSON.fromJson(
                    cuerpo, new TypeToken<List<SolicitudPrueba>>() {}.getType());

            if (seguimientos == null || seguimientos.contains(null)) {
                throw new IllegalArgumentException(
                        "Listado de seguimientos no valido");
            }

            for (SolicitudPrueba solicitud : seguimientos) {

                if (!solicitud.esSeguimiento()
                        || solicitud.getUnidad() == null
                        || solicitud.getNumeroRepeticiones() == null
                        || solicitud.getEstado() == null) {

                    throw new IllegalArgumentException(
                            "Datos del seguimiento incompletos");
                }
            }

            return seguimientos;

        } catch (RuntimeException e) {
            throw new ServicioNoDisponibleException(
                    "La respuesta de seguimientos no es valida", e);
        }
    }

    @Override
    public List<RevisionPeriodica> listarMisRevisiones(Usuario usuario)
            throws SinPermisoException {

        String cuerpo = obtener(usuario, "/seguimientos/revisiones");

        try {
            List<RevisionPeriodica> revisiones = GSON.fromJson(
                    cuerpo, new TypeToken<List<RevisionPeriodica>>() {}.getType());

            if (revisiones == null || revisiones.contains(null)) {
                throw new IllegalArgumentException(
                        "Listado de revisiones no valido");
            }

            for (RevisionPeriodica revision : revisiones) {

                if (revision.estado() == null
                        || revision.numero() < 1
                        || revision.numero() > revision.total()) {

                    throw new IllegalArgumentException(
                            "Datos de la revision incompletos");
                }
            }

            return revisiones;

        } catch (RuntimeException e) {
            throw new ServicioNoDisponibleException(
                    "La respuesta de revisiones no es valida", e);
        }
    }

    private String obtener(Usuario usuario, String ruta)
            throws SinPermisoException {

        if (usuario == null
                || usuario.nombre() == null
                || usuario.nombre().isBlank()
                || usuario.rol() != Rol.PACIENTE) {

            throw new SinPermisoException(
                    "Solo los pacientes pueden ver sus pruebas de seguimiento");
        }

        HttpRequest peticion = HttpRequest.newBuilder()
                .uri(URI.create(urlBase + ruta))
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json")
                .header("X-Usuario", usuario.nombre())
                .header("X-Rol", usuario.rol().name())
                .GET()
                .build();

        HttpResponse<String> respuesta;

        try {
            respuesta = http.send(peticion, HttpResponse.BodyHandlers.ofString());

        } catch (IOException e) {
            throw new ServicioNoDisponibleException(
                    "No se pudo conectar con el servidor", e);

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();

            throw new ServicioNoDisponibleException(
                    "La peticion fue interrumpida", e);
        }

        if (respuesta.statusCode() == 403) {
            throw new SinPermisoException(mensajeError(respuesta.body()));
        }

        if (respuesta.statusCode() != 200) {
            throw new ServicioNoDisponibleException(
                    "Error del servidor: " + respuesta.statusCode());
        }

        return respuesta.body();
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

        return "No tienes permiso para ver las pruebas de seguimiento";
    }
}
