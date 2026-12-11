package reporte;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import com.google.gson.Gson;
import com.google.gson.JsonObject;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import paciente.ControlAcceso;
import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

/** CU43: comunicación HTTP/JSON. */
public final class EstadisticasGlobalesServidorHttp {

    private static final String RUTA = "/estadisticas/globales";

    private static final Gson GSON = new Gson();

    private EstadisticasGlobalesServidorHttp() {
    }

    public static void registrar(
            HttpServer servidor,
            EstadisticasGlobalesService servicio) {

        servidor.createContext(RUTA, exchange -> {

            try {

                atender(exchange, servicio);

            } catch (SinPermisoException e) {

                responder(exchange, 403,
                        error("SIN_PERMISO", e.getMessage()));

            } catch (RuntimeException e) {

                responder(exchange, 500,
                        error("ERROR_INTERNO",
                                "No se pudieron generar las estadísticas"));

            } finally {

                exchange.close();
            }
        });
    }

    private static void atender(
            HttpExchange exchange,
            EstadisticasGlobalesService servicio)
            throws IOException, SinPermisoException {

        if (!RUTA.equals(exchange.getRequestURI().getPath())) {

            responder(exchange, 404,
                    error("NO_ENCONTRADO", "Ruta inexistente"));

            return;
        }

        if (!"GET".equals(exchange.getRequestMethod())) {

            exchange.getResponseHeaders().set("Allow", "GET");

            responder(exchange, 405,
                    error("METODO_NO_PERMITIDO",
                            "Método no permitido"));

            return;
        }

        Usuario usuario = usuario(exchange);

        ControlAcceso.exigir(usuario, Rol.ADMINISTRADOR);

        String consulta = exchange.getRequestURI().getRawQuery();

        if (consulta != null && !consulta.isEmpty()) {

            responder(exchange, 400,
                    error("DATOS_INVALIDOS",
                            "La consulta no admite parámetros"));

            return;
        }

        EstadisticasGlobales estadisticas =
                servicio.generarEstadisticasGlobales(usuario);

        responder(exchange, 200, GSON.toJson(estadisticas));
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

    private static String error(String codigo, String mensaje) {

        JsonObject json = new JsonObject();

        json.addProperty("error", codigo);
        json.addProperty("mensaje", mensaje);

        return json.toString();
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