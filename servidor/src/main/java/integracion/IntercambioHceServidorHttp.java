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

/** Rutas HTTP del intercambio de informes con la HCE (CU46). */
public final class IntercambioHceServidorHttp {

    private static final String RUTA = "/hce";
    private static final Gson GSON = HceJson.GSON;

    private IntercambioHceServidorHttp() {
    }

    public static void registrar(
            HttpServer servidor, IntercambioHceService servicio) {
        if (servidor == null || servicio == null) {
            throw new IllegalArgumentException(
                    "El servidor y el servicio son obligatorios");
        }

        servidor.createContext(RUTA, exchange -> {
            try {
                atender(exchange, servicio);
            } catch (SinPermisoException e) {
                error(exchange, 403, e.getMessage());
            } catch (HceException e) {
                error(exchange, e.getEstado(), e.getMessage());
            } catch (IllegalArgumentException e) {
                error(exchange, 400, "Datos incorrectos");
            } finally {
                exchange.close();
            }
        });
    }

    private static void atender(
            HttpExchange exchange, IntercambioHceService servicio)
            throws IOException, SinPermisoException, HceException {

        String ruta = exchange.getRequestURI().getPath();
        String metodo = exchange.getRequestMethod();
        Usuario usuario = usuario(exchange);

        if (ruta.startsWith(RUTA + "/informes/")
                && ruta.endsWith("/enviar")) {
            if (!"POST".equals(metodo)) {
                error(exchange, 405, "Método no permitido");
                return;
            }

            String id = ruta.substring(
                    (RUTA + "/informes/").length(),
                    ruta.length() - "/enviar".length());
            long informeId = Long.parseLong(id);
            responder(exchange, 200,
                    GSON.toJson(servicio.enviar(usuario, informeId)));
            return;
        }

        if (ruta.startsWith(RUTA + "/pacientes/")
                && ruta.endsWith("/informes")) {
            if (!"GET".equals(metodo)) {
                error(exchange, 405, "Método no permitido");
                return;
            }

            String id = ruta.substring(
                    (RUTA + "/pacientes/").length(),
                    ruta.length() - "/informes".length());
            long pacienteId = Long.parseLong(id);
            responder(exchange, 200,
                    GSON.toJson(
                            servicio.consultarInformes(usuario, pacienteId)));
            return;
        }

        error(exchange, 404, "Ruta inexistente");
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
