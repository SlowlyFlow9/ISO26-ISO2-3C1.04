package auditoria;

import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSerializer;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

/**
 * CU40 - Ruta HTTP de la consulta de actividades (D-067), con JSON (D-022):
 * GET /auditoria/actividades?usuario=&recurso=&desde=&hasta= (fechas en formato ISO, 2026-12-09).
 */
public final class AuditoriaActividadesServidorHttp {

    private static final String RUTA = "/auditoria/actividades";

    //Las fechas se envian en formato ISO, como en el resto de rutas (D-022)
    private static final Gson GSON = new GsonBuilder()
            .registerTypeAdapter(LocalDateTime.class,
                    (JsonSerializer<LocalDateTime>) (fecha, tipo, contexto) -> new JsonPrimitive(fecha.toString()))
            .create();

    private AuditoriaActividadesServidorHttp() {
    }

    //Registra la ruta de CU40 en un servidor HTTP existente
    public static void registrar(HttpServer servidor, AuditoriaActividadesService servicio) {

        if (servidor == null || servicio == null) {
            throw new IllegalArgumentException("El servidor y el servicio son obligatorios");
        }

        servidor.createContext(RUTA, exchange -> {
            try {
                atender(exchange, servicio);

            } catch (SinPermisoException e) {
                responder(exchange, 403, error("SIN_PERMISO"));

            } catch (IllegalArgumentException | DateTimeParseException e) {
                responder(exchange, 400, error("DATOS_INVALIDOS"));

            } catch (RuntimeException e) {
                responder(exchange, 500, error("ERROR_INTERNO"));
            }
        });
    }

    private static void atender(HttpExchange exchange, AuditoriaActividadesService servicio)
            throws IOException, SinPermisoException {

        String ruta = exchange.getRequestURI().getPath();
        if (!ruta.equals(RUTA) && !ruta.equals(RUTA + "/")) {
            responder(exchange, 404, error("NO_ENCONTRADO"));
            return;
        }
        if (!exchange.getRequestMethod().equals("GET")) {
            responder(exchange, 405, error("METODO_NO_PERMITIDO"));
            return;
        }
        FiltroActividades filtro = leerFiltro(exchange.getRequestURI().getRawQuery());
        responder(exchange, 200, GSON.toJson(servicio.consultar(usuario(exchange), filtro)));
    }

    //Lee los filtros opcionales de la consulta; una fecha mal escrita produce un 400
    static FiltroActividades leerFiltro(String consulta) {
        String usuario = null;
        String recurso = null;
        LocalDate desde = null;
        LocalDate hasta = null;
        if (consulta != null) {
            for (String parametro : consulta.split("&")) {
                int igual = parametro.indexOf('=');
                if (igual <= 0) {
                    continue;
                }
                String nombre = URLDecoder.decode(parametro.substring(0, igual), StandardCharsets.UTF_8);
                String valor = URLDecoder.decode(parametro.substring(igual + 1), StandardCharsets.UTF_8).trim();
                if (valor.isEmpty()) {
                    continue;
                }
                switch (nombre) {
                    case "usuario" -> usuario = valor;
                    case "recurso" -> recurso = valor;
                    case "desde" -> desde = LocalDate.parse(valor);
                    case "hasta" -> hasta = LocalDate.parse(valor);
                    default -> {
                        //Los parametros desconocidos se ignoran
                    }
                }
            }
        }
        return new FiltroActividades(usuario, recurso, desde, hasta);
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
