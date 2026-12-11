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

/** Ruta HTTP de sincronización con el sistema de admisión (CU47). */
public final class SincronizacionAdmisionServidorHttp {

    private static final Gson GSON = new Gson();

    private static final String RUTA = "/admision/sincronizar";

    private SincronizacionAdmisionServidorHttp() {
    }

    public static void registrar(
            HttpServer servidor,
            SincronizacionAdmisionService servicio) {

        servidor.createContext("/admision", exchange -> {

            try {

                if (!RUTA.equals(
                        exchange.getRequestURI().getPath())) {

                    error(exchange, 404, "Ruta inexistente");

                } else if (!"POST".equals(
                        exchange.getRequestMethod())) {

                    exchange.getResponseHeaders().set(
                            "Allow", "POST");

                    error(exchange, 405, "Método no permitido");

                } else {

                    ResultadoSincronizacionAdmision resultado =
                            servicio.sincronizarPacientes(usuario(exchange));

                    responder(exchange, 200,
                            GSON.toJson(resultado));
                }

            } catch (SinPermisoException e) {

                error(exchange, 403, e.getMessage());

            } catch (AdmisionException e) {

                error(exchange, e.getEstado(), e.getMessage());

            } finally {

                exchange.close();
            }
        });
    }

    private static Usuario usuario(HttpExchange exchange) {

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

    private static void error(
            HttpExchange exchange,
            int estado,
            String mensaje) throws IOException {

        JsonObject json = new JsonObject();
        json.addProperty("error", mensaje);

        responder(exchange, estado, json.toString());
    }

    private static void responder(
            HttpExchange exchange,
            int estado,
            String cuerpo) throws IOException {

        byte[] bytes = cuerpo.getBytes(StandardCharsets.UTF_8);

        exchange.getResponseHeaders().set(
                "Content-Type", "application/json; charset=utf-8");

        exchange.sendResponseHeaders(estado, bytes.length);

        try (var salida = exchange.getResponseBody()) {
            salida.write(bytes);
        }
    }
}