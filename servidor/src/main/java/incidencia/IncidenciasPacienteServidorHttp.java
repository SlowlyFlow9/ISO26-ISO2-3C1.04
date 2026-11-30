package incidencia;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSerializer;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import cita.CitaNoEncontradaException;
import cita.PacienteNoVinculadoException;
import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

/**
 * CU07: Comunicación HTTP de incidencias del paciente.
 */
public final class IncidenciasPacienteServidorHttp {

    private static final Gson GSON = new GsonBuilder()
            .registerTypeAdapter(
                    LocalDateTime.class,
                    (JsonSerializer<LocalDateTime>)
                    (fecha, tipo, contexto) ->
                            new JsonPrimitive(fecha.toString()))
            .create();

    private IncidenciasPacienteServidorHttp() {
    }

    public static void registrar(
            HttpServer servidor,
            IncidenciasPacienteService servicio) {

        if (servidor == null || servicio == null) {
            throw new IllegalArgumentException(
                    "Servidor y servicio obligatorios");
        }

        servidor.createContext(
                "/incidencias-pacientes", exchange -> {

            try {
                atender(exchange, servicio);

            } catch (SinPermisoException
                    | PacienteNoVinculadoException e) {

                responder(exchange, 403,
                        error("SIN_PERMISO", e.getMessage()));

            } catch (CitaNoEncontradaException e) {

                responder(exchange, 404,
                        error("NO_ENCONTRADA", e.getMessage()));

            } catch (IllegalArgumentException e) {

                responder(exchange, 400,
                        error("DATOS_INVALIDOS", e.getMessage()));

            } catch (RuntimeException e) {

                responder(exchange, 500,
                        error("ERROR_INTERNO",
                                "Error interno del servidor"));
            }
        });
    }

    private static void atender(
            HttpExchange exchange,
            IncidenciasPacienteService servicio)
            throws IOException, SinPermisoException,
                   PacienteNoVinculadoException,
                   CitaNoEncontradaException {

        String ruta = exchange.getRequestURI().getPath();

        if (!ruta.equals("/incidencias-pacientes")) {
            responder(exchange, 404,
                    error("NO_ENCONTRADA", null));
            return;
        }

        if (!exchange.getRequestMethod().equals("POST")) {
            responder(exchange, 405,
                    error("METODO_NO_PERMITIDO", null));
            return;
        }

        Usuario usuario = leerUsuario(exchange);
        DatosIncidenciaPaciente datos = leerDatos(exchange);

        IncidenciaPaciente incidencia =
                servicio.comunicarIncidencia(usuario, datos);

        responder(exchange, 201,
                GSON.toJson(incidencia));
    }

    private static Usuario leerUsuario(
            HttpExchange exchange) {

        String nombre = exchange.getRequestHeaders()
                .getFirst("X-Usuario");

        String rol = exchange.getRequestHeaders()
                .getFirst("X-Rol");

        if (nombre == null || nombre.isBlank()
                || rol == null) {
            return null;
        }

        try {
            return new Usuario(nombre, Rol.valueOf(rol));

        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static DatosIncidenciaPaciente leerDatos(
            HttpExchange exchange) throws IOException {

        String cuerpo = new String(
                exchange.getRequestBody().readAllBytes(),
                StandardCharsets.UTF_8);

        try {
            JsonElement elemento = JsonParser.parseString(cuerpo);

            if (!elemento.isJsonObject()) {
                throw new IllegalArgumentException(
                        "Se necesita un objeto JSON");
            }

            JsonObject json = elemento.getAsJsonObject();

            // la identidad y la fecha las asigna el servidor
            if (json.has("id")
                    || json.has("pacienteId")
                    || json.has("fechaHora")) {

                throw new IllegalArgumentException(
                        "No se pueden enviar datos del servidor");
            }

            if (!json.has("descripcion")
                    || !json.get("descripcion").isJsonPrimitive()
                    || !json.getAsJsonPrimitive(
                            "descripcion").isString()) {

                throw new IllegalArgumentException(
                        "La descripcion debe ser un texto");
            }

            String descripcion =
                    json.get("descripcion").getAsString();

            Long citaId = null;

            if (json.has("citaId")
                    && !json.get("citaId").isJsonNull()) {

                JsonElement valor = json.get("citaId");

                if (!valor.isJsonPrimitive()
                        || !valor.getAsJsonPrimitive().isNumber()) {

                    throw new IllegalArgumentException(
                            "El identificador de cita no es valido");
                }

                citaId = Long.parseLong(valor.getAsString());
            }

            return new DatosIncidenciaPaciente(
                    descripcion, citaId);

        } catch (RuntimeException e) {

            throw new IllegalArgumentException(
                    "Los datos de la incidencia no son validos", e);
        }
    }

    private static String error(
            String codigo,
            String mensaje) {

        JsonObject json = new JsonObject();
        json.addProperty("error", codigo);

        if (mensaje != null) {
            json.addProperty("mensaje", mensaje);
        }

        return json.toString();
    }

    private static void responder(
            HttpExchange exchange,
            int estado,
            String cuerpo) throws IOException {

        byte[] datos = cuerpo.getBytes(StandardCharsets.UTF_8);

        exchange.getResponseHeaders().set(
                "Content-Type",
                "application/json; charset=utf-8");

        exchange.sendResponseHeaders(estado, datos.length);

        try (var salida = exchange.getResponseBody()) {
            salida.write(datos);
        }
    }
}
