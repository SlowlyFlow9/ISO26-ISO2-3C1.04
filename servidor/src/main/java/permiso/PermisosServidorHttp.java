package permiso;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.NoSuchElementException;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSerializer;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

/**
 * CU39 - Rutas HTTP de la gestion de permisos (D-066), con JSON (D-022):
 * GET /permisos, GET y PUT /permisos/roles/{rolId} y GET /permisos/roles/{rolId}/historial.
 */
public final class PermisosServidorHttp {

    private static final String RUTA = "/permisos";
    private static final String RUTA_ROLES = RUTA + "/roles/";
    private static final String HISTORIAL = "/historial";

    //Las fechas se envian en formato ISO, como en el resto de rutas (D-022); no se recibe ninguna
    private static final Gson GSON = new GsonBuilder()
            .registerTypeAdapter(LocalDateTime.class,
                    (JsonSerializer<LocalDateTime>) (fecha, tipo, contexto) -> new JsonPrimitive(fecha.toString()))
            .create();

    private PermisosServidorHttp() {
    }

    //Registra las rutas de CU39 en un servidor HTTP existente
    public static void registrar(HttpServer servidor, PermisosService servicio) {

        if (servidor == null || servicio == null) {
            throw new IllegalArgumentException("El servidor y el servicio son obligatorios");
        }

        servidor.createContext(RUTA, exchange -> {
            try {
                atender(exchange, servicio);

            } catch (SinPermisoException e) {
                responder(exchange, 403, error("SIN_PERMISO"));

            } catch (NoSuchElementException e) {
                responder(exchange, 404, error("NO_ENCONTRADO"));

            } catch (PermisosNoModificablesException e) {
                responder(exchange, 409, error("ROL_NO_MODIFICABLE"));

            } catch (IllegalArgumentException | JsonParseException e) {
                responder(exchange, 400, error("DATOS_INVALIDOS"));

            } catch (RuntimeException e) {
                responder(exchange, 500, error("ERROR_INTERNO"));
            }
        });
    }

    private static void atender(HttpExchange exchange, PermisosService servicio)
            throws IOException, SinPermisoException {

        String ruta = exchange.getRequestURI().getPath();
        String metodo = exchange.getRequestMethod();

        //GET /permisos
        if (ruta.equals(RUTA) || ruta.equals(RUTA + "/")) {
            if (!metodo.equals("GET")) {
                responder(exchange, 405, error("METODO_NO_PERMITIDO"));
                return;
            }
            responder(exchange, 200, GSON.toJson(servicio.consultarCatalogo(usuario(exchange))));
            return;
        }

        //GET /permisos/roles/{rolId}/historial
        if (ruta.startsWith(RUTA_ROLES) && ruta.endsWith(HISTORIAL)) {
            if (!metodo.equals("GET")) {
                responder(exchange, 405, error("METODO_NO_PERMITIDO"));
                return;
            }
            long rolId = leerId(ruta.substring(RUTA_ROLES.length(), ruta.length() - HISTORIAL.length()));
            responder(exchange, 200, GSON.toJson(servicio.consultarHistorial(usuario(exchange), rolId)));
            return;
        }

        //GET y PUT /permisos/roles/{rolId}
        if (ruta.startsWith(RUTA_ROLES)) {
            if (metodo.equals("GET")) {
                long rolId = leerId(ruta.substring(RUTA_ROLES.length()));
                responder(exchange, 200, GSON.toJson(servicio.consultarPermisosDeRol(usuario(exchange), rolId)));
                return;
            }
            if (metodo.equals("PUT")) {
                long rolId = leerId(ruta.substring(RUTA_ROLES.length()));
                String cuerpo = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                DatosPermisos datos = GSON.fromJson(cuerpo, DatosPermisos.class);
                responder(exchange, 200, GSON.toJson(servicio.asignarPermisos(usuario(exchange), rolId, datos)));
                return;
            }
            responder(exchange, 405, error("METODO_NO_PERMITIDO"));
            return;
        }

        responder(exchange, 404, error("NO_ENCONTRADO"));
    }

    //El identificador del rol debe ser un numero positivo; si no, NumberFormatException o IllegalArgumentException (400)
    static long leerId(String texto) {
        long id = Long.parseLong(texto.trim());
        if (id <= 0) {
            throw new IllegalArgumentException("El identificador debe ser positivo");
        }
        return id;
    }

    //Usuario provisional de las cabeceras X-Usuario y X-Rol (D-023); null si faltan o no son validas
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

    private static String error(String codigo) {
        return "{\"error\":\"" + codigo + "\"}";
    }

    private static void responder(HttpExchange exchange, int estado, String cuerpo) throws IOException {
        byte[] bytes = cuerpo.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(estado, bytes.length);
        try (var salida = exchange.getResponseBody()) {
            salida.write(bytes);
        }
    }
}
