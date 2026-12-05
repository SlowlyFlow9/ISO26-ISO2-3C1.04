package solicitud;

import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.HashMap;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import paciente.DatosInvalidosException;
import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

/** Comunicación HTTP/JSON de estadísticas de solicitudes (CU21, D-061). */
public final class EstadisticasSolicitudesServidorHttp {

    private static final String RUTA = "/estadisticas/solicitudes";
    private static final Gson GSON = new Gson();

    private EstadisticasSolicitudesServidorHttp() { }

    public static void registrar(
            HttpServer servidor,
            EstadisticasSolicitudesService servicio) {
        servidor.createContext(RUTA, exchange -> {
            try {
                atender(exchange, servicio);
            } catch (SinPermisoException e) {
                responder(exchange, 403,
                        error("SIN_PERMISO", e.getMessage()));
            } catch (DatosInvalidosException
                    | IllegalArgumentException
                    | DateTimeParseException e) {
                responder(exchange, 400,
                        error("DATOS_INVALIDOS", e.getMessage()));
            } finally {
                exchange.close();
            }
        });
    }

    private static void atender(
            HttpExchange exchange,
            EstadisticasSolicitudesService servicio)
            throws IOException, SinPermisoException,
            DatosInvalidosException {
        if (!exchange.getRequestURI().getPath().equals(RUTA)) {
            responder(exchange, 404,
                    error("NO_ENCONTRADO", "Ruta inexistente"));
            return;
        }
        if (!exchange.getRequestMethod().equals("GET")) {
            responder(exchange, 405,
                    error("METODO_NO_PERMITIDO", "Método no permitido"));
            return;
        }

        Map<String, String> parametros = leerParametros(
                exchange.getRequestURI().getRawQuery());
        LocalDate desde = leerFecha(parametros.get("desde"));
        LocalDate hasta = leerFecha(parametros.get("hasta"));

        EstadisticasSolicitudes resultado = servicio.consultar(
                usuario(exchange), desde, hasta);
        responder(exchange, 200, GSON.toJson(resultado));
    }

    private static LocalDate leerFecha(String valor) {
        return valor == null ? null : LocalDate.parse(valor);
    }

    private static Map<String, String> leerParametros(String consulta) {
        Map<String, String> parametros = new HashMap<>();
        if (consulta == null || consulta.isBlank()) {
            return parametros;
        }

        for (String parametro : consulta.split("&")) {
            String[] partes = parametro.split("=", 2);
            if (partes.length != 2) {
                throw new IllegalArgumentException(
                        "Parámetro incorrecto");
            }
            String nombre = URLDecoder.decode(
                    partes[0], StandardCharsets.UTF_8);
            String valor = URLDecoder.decode(
                    partes[1], StandardCharsets.UTF_8);
            if (!nombre.equals("desde") && !nombre.equals("hasta")) {
                throw new IllegalArgumentException(
                        "Parámetro desconocido");
            }
            if (parametros.putIfAbsent(nombre, valor) != null) {
                throw new IllegalArgumentException(
                        "Parámetro duplicado");
            }
        }
        return parametros;
    }

    private static Usuario usuario(HttpExchange exchange) {
        String nombre = exchange.getRequestHeaders()
                .getFirst("X-Usuario");
        String rol = exchange.getRequestHeaders()
                .getFirst("X-Rol");
        String medicoId = exchange.getRequestHeaders()
                .getFirst("X-Medico-Id");
        if (nombre == null || nombre.isBlank()
                || rol == null || medicoId == null) {
            return null;
        }
        try {
            long id = Long.parseLong(medicoId);
            if (id <= 0) {
                return null;
            }
            return new Usuario(nombre, Rol.valueOf(rol), id);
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
