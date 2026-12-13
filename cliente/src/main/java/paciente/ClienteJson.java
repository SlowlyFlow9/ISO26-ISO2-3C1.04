package paciente;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSerializer;

/** Peticiones HTTP/JSON comunes a los clientes de CU25, CU33 y CU34 (D-022 y D-023). */
public final class ClienteJson {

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

    /** Respuesta del servidor; en los errores trae el código y el mensaje. */
    public record Respuesta(int estado, String cuerpo) {

        public boolean correcta() {
            return estado == 200 || estado == 201;
        }

        public String codigo() {
            return campo("error", "");
        }

        public String mensaje() {
            return campo("mensaje", "Error HTTP " + estado);
        }

        private String campo(String nombre, String porDefecto) {
            try {
                return JsonParser.parseString(cuerpo).getAsJsonObject().get(nombre).getAsString();
            } catch (RuntimeException e) {
                return porDefecto;
            }
        }
    }

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final String urlBase;

    public ClienteJson(String urlBase) {
        if (urlBase == null || urlBase.isBlank()) {
            throw new IllegalArgumentException("La dirección del servidor es obligatoria");
        }
        String direccion = urlBase.trim();
        this.urlBase = direccion.endsWith("/")
                ? direccion.substring(0, direccion.length() - 1)
                : direccion;
    }

    public Respuesta enviar(Usuario usuario, String metodo, String ruta, Object cuerpo) {
        HttpRequest.Builder peticion = HttpRequest.newBuilder(URI.create(urlBase + ruta))
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
                .method(metodo, cuerpo == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(GSON.toJson(cuerpo)));
        if (usuario != null) {
            peticion.header("X-Usuario", usuario.nombre()).header("X-Rol", usuario.rol().name());
        }
        try {
            HttpResponse<String> respuesta = http.send(peticion.build(), HttpResponse.BodyHandlers.ofString());
            return new Respuesta(respuesta.statusCode(), respuesta.body());
        } catch (IOException e) {
            throw new ServicioNoDisponibleException("No se pudo conectar con el servidor", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ServicioNoDisponibleException("La petición fue interrumpida", e);
        }
    }

    /** Convierte el cuerpo de una respuesta correcta; si no se entiende, el servicio no está disponible. */
    public static <T> T leer(Respuesta respuesta, java.lang.reflect.Type tipo) {
        try {
            T datos = GSON.fromJson(respuesta.cuerpo(), tipo);
            if (datos == null) {
                throw new JsonParseException("Respuesta vacía");
            }
            return datos;
        } catch (RuntimeException e) {
            throw new ServicioNoDisponibleException("La respuesta del servidor no es válida", e);
        }
    }
}
