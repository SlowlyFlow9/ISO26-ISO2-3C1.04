package integracion;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import paciente.ControlAcceso;
import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

/** Rutas HTTP del intercambio RIS (CU48). */
public final class IntercambioRisServidorHttp {

    private static final Gson GSON = new Gson();

    private record Peticion(long sistemaId, long solicitudId) {
    }

    private IntercambioRisServidorHttp() {
    }

    public static void registrar(
            HttpServer servidor, IntercambioRisService servicio) {

        servidor.createContext("/ris", exchange -> {
            try {
                atender(exchange, servicio);
            } catch (SinPermisoException e) {
                error(exchange, 403, e.getMessage());
            } catch (RisException e) {
                error(exchange, e.getEstado(), e.getMessage());
            } catch (JsonParseException | IllegalArgumentException e) {
                error(exchange, 400, "Datos incorrectos");
            } finally {
                exchange.close();
            }
        });
    }

    private static void atender(HttpExchange exchange,
            IntercambioRisService servicio)
            throws IOException, SinPermisoException, RisException {

        String ruta = exchange.getRequestURI().getPath();

        if (!ruta.equals("/ris/enviar")
                && !ruta.equals("/ris/recibir")) {
            error(exchange, 404, "Ruta inexistente");
            return;
        }

        if (!exchange.getRequestMethod().equals("POST")) {
            error(exchange, 405, "Método no permitido");
            return;
        }

        Usuario usuario = usuario(exchange);
        ControlAcceso.exigir(usuario, Rol.ADMINISTRADOR);

        byte[] bytes = exchange.getRequestBody().readNBytes(4097);

        if (bytes.length > 4096) {
            error(exchange, 400, "Petición demasiado grande");
            return;
        }

        String cuerpo = new String(bytes, StandardCharsets.UTF_8);
        Peticion datos = GSON.fromJson(cuerpo, Peticion.class);

        if (datos == null) {
            error(exchange, 400, "Los datos son obligatorios");
            return;
        }

        IntercambioRisService.Resultado resultado;

        if (ruta.equals("/ris/enviar")) {
            resultado = servicio.enviar(usuario,
                    datos.sistemaId(), datos.solicitudId());
        } else {
            resultado = servicio.recibir(usuario,
                    datos.sistemaId(), datos.solicitudId());
        }

        responder(exchange, 200, GSON.toJson(resultado));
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
