package reporte;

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

import paciente.ControlAcceso;
import paciente.DatosInvalidosException;
import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;
import solicitud.Prioridad;

/** Comunicación HTTP/JSON del informe de tiempos de espera (CU31, D-063). */
public final class TiemposEsperaServidorHttp {

    private static final String RUTA =
            "/reportes/tiempos-espera";
    private static final Gson GSON = new Gson();

    private TiemposEsperaServidorHttp() {
    }

    public static void registrar(
            HttpServer servidor,
            TiemposEsperaService servicio) {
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
            TiemposEsperaService servicio)
            throws IOException,
            SinPermisoException,
            DatosInvalidosException {
        if (!exchange.getRequestURI().getPath().equals(RUTA)) {
            responder(exchange, 404,
                    error("NO_ENCONTRADO", "Ruta inexistente"));
            return;
        }

        if (!exchange.getRequestMethod().equals("GET")) {
            responder(exchange, 405,
                    error("METODO_NO_PERMITIDO",
                            "Método no permitido"));
            return;
        }

        Usuario solicitante = usuario(exchange);
        ControlAcceso.exigir(
                solicitante, Rol.PERSONAL_ADMINISTRATIVO);

        Map<String, String> parametros = leerParametros(
                exchange.getRequestURI().getRawQuery());
        InformeTiemposEspera informe = servicio.generar(
                solicitante,
                LocalDate.parse(parametros.get("desde")),
                LocalDate.parse(parametros.get("hasta")),
                leerId(parametros.get("tipoPruebaId")),
                leerPrioridad(parametros.get("prioridad")));
        responder(exchange, 200, GSON.toJson(informe));
    }

    private static Map<String, String> leerParametros(
            String consulta) {
        Map<String, String> parametros = new HashMap<>();
        if (consulta == null || consulta.isBlank()) {
            throw new IllegalArgumentException(
                    "Las dos fechas son obligatorias");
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
            if (!nombre.equals("desde")
                    && !nombre.equals("hasta")
                    && !nombre.equals("tipoPruebaId")
                    && !nombre.equals("prioridad")) {
                throw new IllegalArgumentException(
                        "Parámetro desconocido");
            }
            if (parametros.putIfAbsent(nombre, valor) != null) {
                throw new IllegalArgumentException(
                        "Parámetro duplicado");
            }
        }

        if (!parametros.containsKey("desde")
                || !parametros.containsKey("hasta")) {
            throw new IllegalArgumentException(
                    "Las dos fechas son obligatorias");
        }
        return parametros;
    }

    private static Long leerId(String valor) {
        return valor == null ? null : Long.valueOf(valor);
    }

    private static Prioridad leerPrioridad(String valor) {
        return valor == null ? null : Prioridad.valueOf(valor);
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
                "Content-Type",
                "application/json; charset=utf-8");
        exchange.sendResponseHeaders(estado, bytes.length);
        try (var salida = exchange.getResponseBody()) {
            salida.write(bytes);
        }
    }
}
