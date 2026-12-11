package informe;

import java.io.IOException;
import java.lang.reflect.Type;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.LocalDateTime;
import java.util.NoSuchElementException;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSerializationContext;
import com.google.gson.JsonSerializer;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

/**
 * CU15 y CU16 - Rutas HTTP de los informes, con JSON (D-022):
 * CU15 (D-050): GET /informes/pendientes y POST /informes.
 * CU16 (D-051): GET /informes?pacienteId={id} y GET /informes/{id}.
 */
public final class InformesServidorHttp {

    private static final String RUTA = "/informes";

    private static final Gson GSON = new GsonBuilder()
            .registerTypeAdapter(LocalDateTime.class, new AdaptadorFecha())
            .create();

    private InformesServidorHttp() {
    }

    //Registra las rutas de CU15 y CU16 en un servidor HTTP existente
    public static void registrar(HttpServer servidor, InformesService servicio) {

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

            } catch (SolicitudNoInformableException e) {
                responder(exchange, 409, error("ESTADO_NO_PERMITIDO"));

            } catch (IllegalArgumentException | JsonParseException e) {
                responder(exchange, 400, error("DATOS_INVALIDOS"));

            } catch (RuntimeException e) {
                responder(exchange, 500, error("ERROR_INTERNO"));
            }
        });
    }

    private static void atender(HttpExchange exchange, InformesService servicio)
            throws IOException, SinPermisoException {

        String ruta = exchange.getRequestURI().getPath();
        String metodo = exchange.getRequestMethod();

        //GET /informes/pendientes
        if (ruta.equals(RUTA + "/pendientes")) {
            if (!metodo.equals("GET")) {
                responder(exchange, 405, error("METODO_NO_PERMITIDO"));
                return;
            }
            responder(exchange, 200, GSON.toJson(servicio.consultarPendientes(usuario(exchange))));
            return;
        }

        //POST /informes (CU15) y GET /informes?pacienteId= (CU16)
        if (ruta.equals(RUTA) || ruta.equals(RUTA + "/")) {
            if (metodo.equals("POST")) {
                String cuerpo = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
                DatosCreacionInforme datos = GSON.fromJson(cuerpo, DatosCreacionInforme.class);
                responder(exchange, 201, GSON.toJson(servicio.crear(usuario(exchange), datos)));
                return;
            }
            if (metodo.equals("GET")) {
                long pacienteId = leerPacienteId(exchange.getRequestURI().getRawQuery());
                responder(exchange, 200, GSON.toJson(servicio.listarPorPaciente(usuario(exchange), pacienteId)));
                return;
            }
            responder(exchange, 405, error("METODO_NO_PERMITIDO"));
            return;
        }

        //GET /informes/{id} (CU16)
        if (ruta.startsWith(RUTA + "/")) {
            if (!metodo.equals("GET")) {
                responder(exchange, 405, error("METODO_NO_PERMITIDO"));
                return;
            }
            long informeId = leerId(ruta.substring((RUTA + "/").length()));
            responder(exchange, 200, GSON.toJson(servicio.consultar(usuario(exchange), informeId)));
            return;
        }

        responder(exchange, 404, error("NO_ENCONTRADO"));
    }

    //CU16: lee el parametro obligatorio ?pacienteId=; si falta o no es un numero produce un 400
    static long leerPacienteId(String consulta) {
        if (consulta != null) {
            for (String parametro : consulta.split("&")) {
                int igual = parametro.indexOf('=');
                if (igual > 0 && URLDecoder.decode(parametro.substring(0, igual), StandardCharsets.UTF_8)
                        .equals("pacienteId")) {
                    return leerId(URLDecoder.decode(parametro.substring(igual + 1), StandardCharsets.UTF_8));
                }
            }
        }
        throw new IllegalArgumentException("Falta el paciente");
    }

    //Un identificador debe ser un numero positivo; si no, NumberFormatException o IllegalArgumentException (400)
    private static long leerId(String texto) {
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

    //Fechas en formato ISO, como en el resto de rutas (D-022)
    private static final class AdaptadorFecha
            implements JsonSerializer<LocalDateTime>, JsonDeserializer<LocalDateTime> {

        @Override
        public JsonElement serialize(LocalDateTime fecha, Type tipo, JsonSerializationContext contexto) {
            return new JsonPrimitive(fecha.toString());
        }

        @Override
        public LocalDateTime deserialize(JsonElement json, Type tipo, JsonDeserializationContext contexto) {
            try {
                return LocalDateTime.parse(json.getAsString());
            } catch (DateTimeException | IllegalStateException e) {
                throw new JsonParseException("Fecha no valida", e);
            }
        }
    }
}
