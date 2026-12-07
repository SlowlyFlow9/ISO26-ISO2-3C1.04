package integracion;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import paciente.DatosInvalidosException;
import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

/** Rutas HTTP/JSON para gestionar el catálogo de CU42. */
public final class SistemasHospitalariosServidorHttp {

    private static final String RUTA = "/sistemas-hospitalarios";
    private static final Gson GSON = new Gson();

    private SistemasHospitalariosServidorHttp() {
    }

    public static void registrar(
            HttpServer servidor,
            SistemasHospitalariosService servicio) {
        if (servidor == null || servicio == null) {
            throw new IllegalArgumentException(
                    "El servidor y el servicio son obligatorios");
        }

        servidor.createContext(RUTA, exchange -> {
            try {
                atender(exchange, servicio);
            } catch (SinPermisoException e) {
                responder(exchange, 403,
                        error("SIN_PERMISO", e.getMessage()));
            } catch (DatosInvalidosException
                    | JsonParseException
                    | IllegalArgumentException e) {
                responder(exchange, 400,
                        error("DATOS_INVALIDOS", e.getMessage()));
            } catch (SistemaHospitalarioNoEncontradoException e) {
                responder(exchange, 404,
                        error("NO_ENCONTRADO", e.getMessage()));
            } finally {
                exchange.close();
            }
        });
    }

    private static void atender(
            HttpExchange exchange,
            SistemasHospitalariosService servicio)
            throws IOException, SinPermisoException,
            DatosInvalidosException,
            SistemaHospitalarioNoEncontradoException {
        String ruta = exchange.getRequestURI().getPath();
        String metodo = exchange.getRequestMethod();
        Usuario solicitante = usuario(exchange);

        if (!ruta.equals(RUTA)
                && !ruta.startsWith(RUTA + "/")) {
            responder(exchange, 404,
                    error("NO_ENCONTRADO", "Ruta inexistente"));
            return;
        }

        if (ruta.equals(RUTA)) {
            if ("GET".equals(metodo)) {
                responder(exchange, 200,
                        GSON.toJson(servicio.listar(solicitante)));
            } else if ("POST".equals(metodo)) {
                SistemaHospitalario creado = servicio.crear(
                        solicitante, leerDatos(exchange));
                exchange.getResponseHeaders().set(
                        "Location", RUTA + "/" + creado.id());
                responder(exchange, 201, GSON.toJson(creado));
            } else {
                responder(exchange, 405,
                        error("METODO_NO_PERMITIDO",
                                "Método no permitido"));
            }
            return;
        }

        long id = obtenerId(ruta.substring(RUTA.length() + 1));
        if (!"PUT".equals(metodo)) {
            responder(exchange, 405,
                    error("METODO_NO_PERMITIDO",
                            "Método no permitido"));
            return;
        }

        SistemaHospitalario modificado = servicio.modificar(
                solicitante, id, leerDatos(exchange));
        responder(exchange, 200, GSON.toJson(modificado));
    }

    private static DatosSistemaHospitalario leerDatos(
            HttpExchange exchange) throws IOException {
        String cuerpo = new String(
                exchange.getRequestBody().readAllBytes(),
                StandardCharsets.UTF_8);
        return GSON.fromJson(cuerpo, DatosSistemaHospitalario.class);
    }

    private static long obtenerId(String texto) {
        long id = Long.parseLong(texto);
        if (id <= 0) {
            throw new IllegalArgumentException(
                    "El identificador no es válido");
        }
        return id;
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
