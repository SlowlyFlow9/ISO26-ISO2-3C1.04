package integracion;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;

/** Comunicación HTTP con el sistema de admisión de prueba (CU47). */
public class AdmisionClienteHttp {

    private static final Gson GSON = new Gson();

    private static final int MAX_BYTES = 5 * 1024 * 1024;

    private final HttpClient cliente = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    public List<DatosPacienteAdmision> consultar(
            SistemaHospitalario sistema) throws AdmisionException {

        URI uri = construirUri(sistema);

        HttpRequest peticion = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(5))
                .header("Accept", "application/json")
                .GET()
                .build();

        try {
            var respuesta = cliente.send(
                    peticion,
                    HttpResponse.BodyHandlers.ofInputStream());

            try (var entrada = respuesta.body()) {

                if (respuesta.statusCode() != 200) {
                    throw new AdmisionException(
                            502,
                            "El sistema de admisión ha rechazado la consulta");
                }

                byte[] datos = entrada.readNBytes(MAX_BYTES + 1);

                if (datos.length > MAX_BYTES) {
                    throw new AdmisionException(
                            502,
                            "La respuesta de admisión es demasiado grande");
                }

                String cuerpo = new String(
                        datos, StandardCharsets.UTF_8);

                DatosPacienteAdmision[] pacientes = GSON.fromJson(
                        cuerpo, DatosPacienteAdmision[].class);

                if (pacientes == null) {
                    throw new AdmisionException(
                            502,
                            "La respuesta de admisión no es válida");
                }

                return Arrays.asList(pacientes);
            }

        } catch (JsonParseException e) {

            throw new AdmisionException(
                    502, "La respuesta de admisión no es válida");

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            throw new AdmisionException(
                    502, "Comunicación interrumpida");

        } catch (IOException e) {

            throw new AdmisionException(
                    502,
                    "No se ha podido comunicar con el sistema de admisión");
        }
    }

    private URI construirUri(SistemaHospitalario sistema)
            throws AdmisionException {

        if (sistema == null || sistema.url() == null) {
            throw new AdmisionException(
                    400, "Falta la URL del sistema de admisión");
        }

        try {

            URI base = URI.create(sistema.url());

            // Solo se permite la comunicación con sistemas de prueba locales.
            if (!"http".equalsIgnoreCase(base.getScheme())
                    || !"127.0.0.1".equals(base.getHost())
                    || base.getUserInfo() != null
                    || base.getQuery() != null
                    || base.getFragment() != null) {

                throw new AdmisionException(
                        400,
                        "Solo se permite un sistema de admisión local de prueba");
            }

            return URI.create(
                    sistema.url().replaceAll("/+$", "")
                            + "/pacientes");

        } catch (IllegalArgumentException e) {

            throw new AdmisionException(
                    400, "URL del sistema de admisión incorrecta");
        }
    }
}