package paciente;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSerializer;
import com.sun.net.httpserver.HttpExchange;

/** Utilidades comunes de las rutas HTTP/JSON de CU25, CU33 y CU34 (D-022 y D-023). */
public final class HttpJson {

    public static final Gson GSON = new GsonBuilder()
            .registerTypeAdapter(LocalDate.class,
                    (JsonSerializer<LocalDate>) (v, t, c) -> new JsonPrimitive(v.toString()))
            .registerTypeAdapter(LocalDate.class,
                    (JsonDeserializer<LocalDate>) (j, t, c) -> LocalDate.parse(j.getAsString()))
            .registerTypeAdapter(LocalTime.class,
                    (JsonSerializer<LocalTime>) (v, t, c) -> new JsonPrimitive(v.toString()))
            .registerTypeAdapter(LocalTime.class,
                    (JsonDeserializer<LocalTime>) (j, t, c) -> LocalTime.parse(j.getAsString()))
            .registerTypeAdapter(LocalDateTime.class,
                    (JsonSerializer<LocalDateTime>) (v, t, c) -> new JsonPrimitive(v.toString()))
            .registerTypeAdapter(LocalDateTime.class,
                    (JsonDeserializer<LocalDateTime>) (j, t, c) -> LocalDateTime.parse(j.getAsString()))
            .create();

    private HttpJson() {
    }

    /** Usuario de las cabeceras X-Usuario y X-Rol, o null si faltan o no son válidas. */
    public static Usuario usuario(HttpExchange exchange) {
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

    public static <T> T leer(HttpExchange exchange, Class<T> tipo) throws IOException {
        String cuerpo = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        T datos = GSON.fromJson(cuerpo, tipo);
        if (datos == null) {
            throw new JsonParseException("Falta el cuerpo de la petición");
        }
        return datos;
    }

    public static void responder(HttpExchange exchange, int estado, Object cuerpo) throws IOException {
        byte[] bytes = GSON.toJson(cuerpo).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(estado, bytes.length);
        try (var salida = exchange.getResponseBody()) {
            salida.write(bytes);
        }
    }

    public static void error(HttpExchange exchange, int estado, String codigo, String mensaje)
            throws IOException {
        JsonObject json = new JsonObject();
        json.addProperty("error", codigo);
        json.addProperty("mensaje", mensaje == null ? codigo : mensaje);
        responder(exchange, estado, json);
    }
}
