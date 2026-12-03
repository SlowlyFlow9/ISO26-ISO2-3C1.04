package rol;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSerializer;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import paciente.ControlAcceso;
import paciente.DatosInvalidosException;
import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

/** CU38: comunicación HTTP/JSON (D-054). */
public final class RolesServidorHttp {

    private static final String RUTA = "/roles";

    private static final Gson GSON = new GsonBuilder()
            .registerTypeAdapter(
                    LocalDateTime.class,
                    (JsonSerializer<LocalDateTime>)
                            (fecha, tipo, contexto) ->
                                    new JsonPrimitive(fecha.toString()))
            .create();

    private RolesServidorHttp() {
    }

    public static void registrar(
            HttpServer servidor, RolesService servicio) {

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

            } catch (RolNoEncontradoException e) {
                responder(exchange, 404,
                        error("NO_ENCONTRADO", e.getMessage()));

            } catch (RolDuplicadoException e) {
                responder(exchange, 409,
                        error("ROL_DUPLICADO", e.getMessage()));

            } catch (RolProtegidoException e) {
                responder(exchange, 409,
                        error("ROL_PROTEGIDO", e.getMessage()));

            } finally {
                exchange.close();
            }
        });
    }

    private static void atender(
            HttpExchange exchange, RolesService servicio)
            throws IOException,
            SinPermisoException,
            DatosInvalidosException,
            RolNoEncontradoException,
            RolDuplicadoException,
            RolProtegidoException {

        String ruta = exchange.getRequestURI().getPath();
        String metodo = exchange.getRequestMethod();

        Usuario solicitante = usuario(exchange);

        ControlAcceso.exigir(
                solicitante, Rol.ADMINISTRADOR);

        if (ruta.equals(RUTA)) {

            if (metodo.equals("GET")) {
                responder(exchange, 200,
                        GSON.toJson(servicio.listar(solicitante)));

            } else if (metodo.equals("POST")) {

                RolSistema creado = servicio.crear(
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

        if (!ruta.startsWith(RUTA + "/")) {
            responder(exchange, 404,
                    error("NO_ENCONTRADO", "Ruta inexistente"));
            return;
        }

        long id = obtenerId(
                ruta.substring(RUTA.length() + 1));

        switch (metodo) {

            case "GET":
                responder(exchange, 200,
                        GSON.toJson(
                                servicio.consultar(solicitante, id)));
                break;

            case "PUT":
                RolSistema modificado = servicio.modificar(
                        solicitante, id, leerDatos(exchange));

                responder(exchange, 200,
                        GSON.toJson(modificado));
                break;

            case "DELETE":
                servicio.desactivar(solicitante, id);
                exchange.sendResponseHeaders(204, -1);
                break;

            default:
                responder(exchange, 405,
                        error("METODO_NO_PERMITIDO",
                                "Método no permitido"));
        }
    }

    private static DatosRol leerDatos(HttpExchange exchange)
            throws IOException {

        String cuerpo = new String(
                exchange.getRequestBody().readAllBytes(),
                StandardCharsets.UTF_8);

        return GSON.fromJson(cuerpo, DatosRol.class);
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