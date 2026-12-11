package auditoria;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSerializer;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

public final class AuditoriaAccesosServidorHttp {

    private static final String RUTA = "/auditoria/accesos";
    private static final Gson GSON = new GsonBuilder()
            .registerTypeAdapter(
                    LocalDateTime.class,
                    (JsonSerializer<LocalDateTime>)
                    (fecha, tipo, contexto) ->
                            new JsonPrimitive(fecha.toString()))
            .create();

    private AuditoriaAccesosServidorHttp() {
    }

    public static void registrar(
            HttpServer servidor,
            AuditoriaAccesosService servicio) {
        if (servidor == null || servicio == null) {
            throw new IllegalArgumentException(
                    "El servidor y el servicio son obligatorios");
        }
        servidor.createContext(RUTA, exchange -> {
            try {
                atender(exchange, servicio);
            } catch (SinPermisoException e) {
                responder(exchange, 403, error("SIN_PERMISO"));
            } catch (RuntimeException e) {
                responder(exchange, 500, error("ERROR_INTERNO"));
            } finally {
                exchange.close();
            }
        });
    }

    private static void atender(
            HttpExchange exchange,
            AuditoriaAccesosService servicio)
            throws IOException, SinPermisoException {
        if (!RUTA.equals(exchange.getRequestURI().getPath())) {
            responder(exchange, 404, error("NO_ENCONTRADO"));
            return;
        }
        if (!"GET".equals(exchange.getRequestMethod())) {
            responder(exchange, 405,
                    error("METODO_NO_PERMITIDO"));
            return;
        }

        List<AccesoClinico> accesos =
                servicio.consultar(leerUsuario(exchange));
        responder(exchange, 200, GSON.toJson(accesos));
    }

    private static Usuario leerUsuario(HttpExchange exchange) {
        String nombre = exchange.getRequestHeaders()
                .getFirst("X-Usuario");
        String rol = exchange.getRequestHeaders()
                .getFirst("X-Rol");
        if (nombre == null || nombre.isBlank() || rol == null) {
            return null;
        }
        try {
            return new Usuario(nombre, Rol.valueOf(rol));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static String error(String codigo) {
        JsonObject respuesta = new JsonObject();
        respuesta.addProperty("error", codigo);
        return respuesta.toString();
    }

    private static void responder(
            HttpExchange exchange,
            int codigo,
            String cuerpo) throws IOException {
        byte[] bytes = cuerpo.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set(
                "Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(codigo, bytes.length);
        try (var salida = exchange.getResponseBody()) {
            salida.write(bytes);
        }
    }
}
