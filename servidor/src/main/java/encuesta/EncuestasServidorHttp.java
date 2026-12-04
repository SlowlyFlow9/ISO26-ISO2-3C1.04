package encuesta;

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
 * CU08: rutas HTTP de las encuestas de satisfacción (D-056).
 *
 * GET /encuestas/pendientes: pruebas realizadas del paciente sin encuesta.
 * POST /encuestas: registra la encuesta de una cita.
 */
public final class EncuestasServidorHttp {

    private static final String CONTEXTO = "/encuestas";
    private static final String PENDIENTES = "/encuestas/pendientes";

    private static final Gson GSON = new GsonBuilder()
            .registerTypeAdapter(
                    LocalDateTime.class,
                    (JsonSerializer<LocalDateTime>)
                    (fecha, tipo, contexto) -> new JsonPrimitive(fecha.toString()))
            .create();

    private EncuestasServidorHttp() {
    }

    public static void registrar(HttpServer servidor, EncuestasService servicio) {

        if (servidor == null || servicio == null) {
            throw new IllegalArgumentException("Servidor y servicio obligatorios");
        }

        servidor.createContext(CONTEXTO, exchange -> {

            try {
                atender(exchange, servicio);

            } catch (SinPermisoException | PacienteNoVinculadoException e) {
                responder(exchange, 403, error("SIN_PERMISO", e.getMessage()));

            } catch (CitaNoEncontradaException e) {
                responder(exchange, 404, error("NO_ENCONTRADA", e.getMessage()));

            } catch (CitaNoValorableException e) {
                responder(exchange, 409, error("NO_VALORABLE", e.getMessage()));

            } catch (IllegalArgumentException e) {
                responder(exchange, 400, error("DATOS_INVALIDOS", e.getMessage()));

            } catch (RuntimeException e) {
                responder(exchange, 500, error("ERROR_INTERNO", "Error interno del servidor"));
            }
        });
    }

    private static void atender(HttpExchange exchange, EncuestasService servicio)
            throws IOException, SinPermisoException, PacienteNoVinculadoException,
                   CitaNoEncontradaException, CitaNoValorableException {

        String ruta = exchange.getRequestURI().getPath();
        String metodo = exchange.getRequestMethod();

        if (ruta.equals(PENDIENTES)) {

            if (!metodo.equals("GET")) {
                responder(exchange, 405, error("METODO_NO_PERMITIDO", null));
                return;
            }

            responder(exchange, 200,
                    GSON.toJson(servicio.listarPendientes(leerUsuario(exchange))));
            return;
        }

        if (ruta.equals(CONTEXTO)) {

            if (!metodo.equals("POST")) {
                responder(exchange, 405, error("METODO_NO_PERMITIDO", null));
                return;
            }

            Usuario usuario = leerUsuario(exchange);
            DatosEncuesta datos = leerDatos(exchange);

            responder(exchange, 201, GSON.toJson(servicio.responder(usuario, datos)));
            return;
        }

        responder(exchange, 404, error("NO_ENCONTRADA", null));
    }

    private static Usuario leerUsuario(HttpExchange exchange) {

        String nombre = exchange.getRequestHeaders().getFirst("X-Usuario");
        String rol = exchange.getRequestHeaders().getFirst("X-Rol");

        if (nombre == null || nombre.isBlank() || rol == null) {
            return null;
        }

        try {
            return new Usuario(nombre, Rol.valueOf(rol));

        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static DatosEncuesta leerDatos(HttpExchange exchange) throws IOException {

        String cuerpo = new String(
                exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);

        try {
            JsonElement elemento = JsonParser.parseString(cuerpo);

            if (!elemento.isJsonObject()) {
                throw new IllegalArgumentException("Se necesita un objeto JSON");
            }

            JsonObject json = elemento.getAsJsonObject();

            // la identidad, el paciente y la fecha los asigna el servidor
            if (json.has("id") || json.has("pacienteId") || json.has("fechaHora")) {
                throw new IllegalArgumentException("No se pueden enviar datos del servidor");
            }

            Long citaId = leerEntero(json, "citaId");
            Long puntuacion = leerEntero(json, "puntuacion");

            String comentario = null;

            if (json.has("comentario") && !json.get("comentario").isJsonNull()) {

                JsonElement valor = json.get("comentario");

                if (!valor.isJsonPrimitive() || !valor.getAsJsonPrimitive().isString()) {
                    throw new IllegalArgumentException("El comentario debe ser un texto");
                }

                comentario = valor.getAsString();
            }

            return new DatosEncuesta(
                    citaId,
                    puntuacion == null ? null : Math.toIntExact(puntuacion),
                    comentario);

        } catch (IllegalArgumentException e) {
            throw e;

        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Los datos de la encuesta no son válidos", e);
        }
    }

    private static Long leerEntero(JsonObject json, String campo) {

        if (!json.has(campo) || json.get(campo).isJsonNull()) {
            return null;
        }

        JsonElement valor = json.get(campo);

        if (!valor.isJsonPrimitive() || !valor.getAsJsonPrimitive().isNumber()) {
            throw new IllegalArgumentException("El campo " + campo + " debe ser un número entero");
        }

        try {
            // Long.parseLong rechaza decimales como 3.5
            return Long.parseLong(valor.getAsString());

        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("El campo " + campo + " debe ser un número entero");
        }
    }

    private static String error(String codigo, String mensaje) {

        JsonObject json = new JsonObject();
        json.addProperty("error", codigo);

        if (mensaje != null) {
            json.addProperty("mensaje", mensaje);
        }

        return json.toString();
    }

    private static void responder(HttpExchange exchange, int estado, String cuerpo)
            throws IOException {

        byte[] datos = cuerpo.getBytes(StandardCharsets.UTF_8);

        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(estado, datos.length);

        try (var salida = exchange.getResponseBody()) {
            salida.write(datos);
        }
    }
}
