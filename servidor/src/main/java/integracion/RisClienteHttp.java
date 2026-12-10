package integracion;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;

/** Comunicación HTTP/JSON con un RIS de prueba (CU48). */
public class RisClienteHttp {

    private static final Gson GSON = new Gson();
    private static final int MAX_BYTES = 40 * 1024 * 1024;

    private final HttpClient cliente = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    public void enviar(SistemaHospitalario sistema, EstudioRis estudio)
            throws RisException {

        String cuerpo = GSON.toJson(estudio);

        if (cuerpo.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw new RisException(400,
                    "El estudio supera el tamaño permitido");
        }

        HttpRequest peticion = peticion(sistema, estudio.solicitudId())
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(cuerpo))
                .build();

        intercambiar(peticion);
    }

    public EstudioRis recibir(SistemaHospitalario sistema, long solicitudId)
            throws RisException {

        HttpRequest peticion = peticion(sistema, solicitudId)
                .GET()
                .build();

        try {
            return GSON.fromJson(intercambiar(peticion), EstudioRis.class);
        } catch (JsonParseException e) {
            throw new RisException(502,
                    "La respuesta del RIS no es válida");
        }
    }

    private HttpRequest.Builder peticion(
            SistemaHospitalario sistema, long solicitudId)
            throws RisException {

        URI uri;

        try {
            uri = URI.create(sistema.url().replaceAll("/+$", "")
                    + "/estudios/" + solicitudId);
        } catch (IllegalArgumentException e) {
            throw new RisException(400, "URL del RIS incorrecta");
        }

        // D-068: integración de prueba, sin enviar datos
        // a sistemas hospitalarios reales.
        if (!"http".equalsIgnoreCase(uri.getScheme())
                || !"127.0.0.1".equals(uri.getHost())
                || uri.getUserInfo() != null
                || uri.getQuery() != null
                || uri.getFragment() != null) {
            throw new RisException(400,
                    "Solo se permite un RIS local de prueba");
        }

        return HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(5))
                .header("Accept", "application/json");
    }

    private String intercambiar(HttpRequest peticion)
            throws RisException {

        try {
            var respuesta = cliente.send(peticion,
                    HttpResponse.BodyHandlers.ofInputStream());

            try (var entrada = respuesta.body()) {

                if (respuesta.statusCode() < 200
                        || respuesta.statusCode() >= 300) {
                    throw new RisException(502,
                            "El RIS ha rechazado la operación");
                }

                byte[] datos = entrada.readNBytes(MAX_BYTES + 1);

                if (datos.length > MAX_BYTES) {
                    throw new RisException(502,
                            "La respuesta del RIS es demasiado grande");
                }

                return new String(datos, StandardCharsets.UTF_8);
            }

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RisException(502, "Comunicación interrumpida");
        } catch (IOException e) {
            throw new RisException(502,
                    "No se ha podido comunicar con el RIS");
        }
    }
}
