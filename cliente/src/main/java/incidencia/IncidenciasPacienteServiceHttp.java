package incidencia;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonParser;

import cita.CitaNoEncontradaException;
import paciente.Rol;
import paciente.ServicioNoDisponibleException;
import paciente.SinPermisoException;
import paciente.Usuario;

/**
 * CU07: Comunicación HTTP de incidencias del paciente
 */

public class IncidenciasPacienteServiceHttp
        implements IncidenciasPacienteService {

    private static final Gson GSON = new GsonBuilder()
            .registerTypeAdapter(
                    LocalDateTime.class,
                    (JsonDeserializer<LocalDateTime>)
                    (json, tipo, contexto) ->
                            LocalDateTime.parse(json.getAsString()))
            .create();

    private final String urlBase;
    private final HttpClient http;

    public IncidenciasPacienteServiceHttp(String urlBase) {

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
    public IncidenciaPaciente comunicarIncidencia(
            Usuario usuario,
            DatosIncidenciaPaciente datos)
            throws SinPermisoException,
                   CitaNoEncontradaException {

        //validaciones de formato del cliente.
        if (usuario == null
                || usuario.nombre() == null
                || usuario.nombre().isBlank()
                || usuario.rol() != Rol.PACIENTE) {

            throw new SinPermisoException(
                    "Esta operacion requiere un paciente valido");
        }

        if (datos == null
                || datos.descripcion() == null
                || datos.descripcion().isBlank()) {

            throw new IllegalArgumentException(
                    "La descripcion es obligatoria");
        }

        if (datos.citaId() != null
                && datos.citaId() <= 0) {

            throw new IllegalArgumentException(
                    "La cita seleccionada no es valida");
        }

        DatosIncidenciaPaciente peticionDatos =
                new DatosIncidenciaPaciente(
                        datos.descripcion().trim(),
                        datos.citaId());

        HttpRequest peticion = HttpRequest.newBuilder()
                .uri(URI.create(
                        urlBase + "/incidencias-pacientes"))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .header("X-Usuario", usuario.nombre())
                .header("X-Rol", usuario.rol().name())
                .POST(HttpRequest.BodyPublishers.ofString(
                        GSON.toJson(peticionDatos)))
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
                    "La peticion fue interrumpida", e);
        }

        if (respuesta.statusCode() == 400) {
            throw new IllegalArgumentException(
                    mensajeError(respuesta.body()));
        }

        if (respuesta.statusCode() == 403) {
            throw new SinPermisoException(
                    mensajeError(respuesta.body()));
        }

        if (respuesta.statusCode() == 404) {
            throw new CitaNoEncontradaException(
                    mensajeError(respuesta.body()));
        }

        if (respuesta.statusCode() != 201) {
            throw new ServicioNoDisponibleException(
                    "Error del servidor: "
                    + respuesta.statusCode());
        }

        try {
            IncidenciaPaciente incidencia =
                    GSON.fromJson(
                            respuesta.body(),
                            IncidenciaPaciente.class);

            if (incidencia == null
                    || incidencia.id() == null
                    || incidencia.id() <= 0
                    || incidencia.pacienteId() <= 0
                    || incidencia.descripcion() == null
                    || incidencia.descripcion().isBlank()
                    || incidencia.fechaHora() == null) {

                throw new IllegalArgumentException(
                        "Datos de incidencia incompletos");
            }

            return incidencia;

        } catch (RuntimeException e) {
            throw new ServicioNoDisponibleException(
                    "La respuesta de incidencia no es valida", e);
        }
    }

    private String mensajeError(String cuerpo) {

        try {
            var json = JsonParser.parseString(
                    cuerpo).getAsJsonObject();

            if (json.has("mensaje")
                    && !json.get("mensaje").isJsonNull()) {

                return json.get("mensaje").getAsString();
            }

        } catch (RuntimeException e) {
            //si no hay mensaje JSON usamos uno general.
        }

        return "No se pudo registrar la incidencia";
    }
}
