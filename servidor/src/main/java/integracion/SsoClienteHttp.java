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

/** Comunicación HTTP/JSON con un SSO local de prueba (CU45, D-069). */
public class SsoClienteHttp {

    private static final Gson GSON = new Gson();
    private static final int MAX_BYTES = 4096;

    /** Identidad tal como la devuelve el SSO. */
    public record Identidad(String usuario, String rol) {
    }

    // Sin redirecciones: el token no puede acabar en otro servidor.
    private final HttpClient cliente = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    public Identidad consultar(SistemaHospitalario sistema, String token)
            throws SsoException {

        HttpRequest peticion = HttpRequest.newBuilder(destino(sistema))
                .timeout(Duration.ofSeconds(5))
                .header("Accept", "application/json")
                .header("Authorization", "Bearer " + token)
                .GET()
                .build();

        try {
            var respuesta = cliente.send(peticion,
                    HttpResponse.BodyHandlers.ofInputStream());

            try (var entrada = respuesta.body()) {

                if (respuesta.statusCode() == 401
                        || respuesta.statusCode() == 403) {
                    throw new SsoException(401, "El SSO ha rechazado el token");
                }

                byte[] datos = entrada.readNBytes(MAX_BYTES + 1);

                if (respuesta.statusCode() != 200 || datos.length > MAX_BYTES) {
                    throw respuestaNoValida();
                }

                Identidad identidad = GSON.fromJson(
                        new String(datos, StandardCharsets.UTF_8),
                        Identidad.class);

                if (identidad == null || identidad.usuario() == null
                        || identidad.rol() == null) {
                    throw respuestaNoValida();
                }

                return identidad;
            }

        } catch (JsonParseException e) {
            throw respuestaNoValida();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SsoException(502, "Comunicación interrumpida");
        } catch (IOException e) {
            throw new SsoException(502, "No se ha podido comunicar con el SSO");
        }
    }

    // D-069: integración de prueba, no se envían credenciales fuera de la máquina.
    private static URI destino(SistemaHospitalario sistema)
            throws SsoException {

        URI uri = URI.create(sistema.url().replaceAll("/+$", "") + "/identidad");

        if (!"http".equalsIgnoreCase(uri.getScheme())
                || !"127.0.0.1".equals(uri.getHost())) {
            throw new SsoException(503, "Solo se permite un SSO local de prueba");
        }

        return uri;
    }

    private static SsoException respuestaNoValida() {
        return new SsoException(502, "La respuesta del SSO no es válida");
    }
}
