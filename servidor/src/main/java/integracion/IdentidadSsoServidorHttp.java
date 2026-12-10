package integracion;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

/** Ruta HTTP de la validación de identidad (CU45). */
public final class IdentidadSsoServidorHttp {

    private static final Gson GSON = new Gson();
    private static final String RUTA = "/sso/validar";
    private static final String PREFIJO = "Bearer ";

    private IdentidadSsoServidorHttp() {
    }

    public static void registrar(
            HttpServer servidor, IdentidadSsoService servicio) {

        servidor.createContext("/sso", exchange -> {
            try {
                if (!exchange.getRequestURI().getPath().equals(RUTA)) {
                    error(exchange, 404, "Ruta inexistente");
                } else if (!exchange.getRequestMethod().equals("POST")) {
                    error(exchange, 405, "Método no permitido");
                } else {
                    responder(exchange, 200, GSON.toJson(
                            servicio.validar(usuario(exchange), token(exchange))));
                }
            } catch (SinPermisoException e) {
                error(exchange, 403, e.getMessage());
            } catch (SsoException e) {
                error(exchange, e.getEstado(), e.getMessage());
            } finally {
                exchange.close();
            }
        });
    }

    private static String token(HttpExchange exchange) {
        String cabecera = exchange.getRequestHeaders().getFirst("Authorization");
        return cabecera != null && cabecera.startsWith(PREFIJO)
                ? cabecera.substring(PREFIJO.length()) : null;
    }

    private static Usuario usuario(HttpExchange exchange) {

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

    private static void error(
            HttpExchange exchange, int estado, String mensaje)
            throws IOException {

        JsonObject json = new JsonObject();
        json.addProperty("error", mensaje);

        responder(exchange, estado, json.toString());
    }

    private static void responder(
            HttpExchange exchange, int estado, String cuerpo)
            throws IOException {

        byte[] bytes = cuerpo.getBytes(StandardCharsets.UTF_8);

        exchange.getResponseHeaders().set(
                "Content-Type", "application/json; charset=utf-8");

        exchange.sendResponseHeaders(estado, bytes.length);

        try (var salida = exchange.getResponseBody()) {
            salida.write(bytes);
        }
    }
}
