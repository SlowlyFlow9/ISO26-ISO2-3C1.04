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

import com.google.gson.JsonParseException;

import informe.InformePrueba;

/** Comunicación HTTP/JSON con una HCE local de prueba (CU46). */
public class HceClienteHttp {

    private static final int MAX_BYTES = 1024 * 1024;

    private final HttpClient cliente = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3))
            .followRedirects(HttpClient.Redirect.NEVER)
            .build();

    public void enviar(SistemaHospitalario sistema, InformePrueba informe)
            throws HceException {

        if (informe == null || informe.id() <= 0) {
            throw new HceException(400, "El informe no es válido");
        }

        String cuerpo = HceJson.GSON.toJson(informe);
        if (cuerpo.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES) {
            throw new HceException(400, "El informe supera el tamaño permitido");
        }

        HttpRequest peticion = peticion(sistema,
                "/informes/" + informe.id())
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(cuerpo))
                .build();

        intercambiar(peticion, false);
    }

    public List<InformePrueba> consultar(
            SistemaHospitalario sistema, long pacienteId)
            throws HceException {

        if (pacienteId <= 0) {
            throw new HceException(400, "El identificador del paciente no es válido");
        }

        HttpRequest peticion = peticion(sistema,
                "/pacientes/" + pacienteId + "/informes")
                .GET()
                .build();

        String cuerpo = intercambiar(peticion, true);

        try {
            InformePrueba[] informes =
                    HceJson.GSON.fromJson(cuerpo, InformePrueba[].class);
            if (informes == null) {
                throw respuestaNoValida();
            }
            return Arrays.asList(informes);
        } catch (JsonParseException e) {
            throw respuestaNoValida();
        }
    }

    private HttpRequest.Builder peticion(
            SistemaHospitalario sistema, String ruta)
            throws HceException {

        if (sistema == null || sistema.url() == null) {
            throw new HceException(400, "La HCE no tiene una URL válida");
        }

        URI uri;
        try {
            uri = URI.create(sistema.url().replaceAll("/+$", "") + ruta);
        } catch (IllegalArgumentException e) {
            throw new HceException(400, "La URL de la HCE no es válida");
        }

        if (!"http".equalsIgnoreCase(uri.getScheme())
                || !"127.0.0.1".equals(uri.getHost())
                || uri.getUserInfo() != null
                || uri.getQuery() != null
                || uri.getFragment() != null) {
            throw new HceException(400,
                    "Solo se permite una HCE local de prueba");
        }

        return HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(5))
                .header("Accept", "application/json");
    }

    private String intercambiar(HttpRequest peticion, boolean requiereCuerpo)
            throws HceException {

        try {
            var respuesta = cliente.send(peticion,
                    HttpResponse.BodyHandlers.ofInputStream());

            try (var entrada = respuesta.body()) {
                int estado = respuesta.statusCode();
                if (estado < 200 || estado >= 300
                        || requiereCuerpo && estado != 200) {
                    throw new HceException(502,
                            "La HCE ha rechazado la operación");
                }

                byte[] datos = entrada.readNBytes(MAX_BYTES + 1);
                if (datos.length > MAX_BYTES) {
                    throw new HceException(502,
                            "La respuesta de la HCE supera el tamaño permitido");
                }
                return new String(datos, StandardCharsets.UTF_8);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new HceException(502, "Comunicación con la HCE interrumpida");
        } catch (IOException e) {
            throw new HceException(502,
                    "No se ha podido comunicar con la HCE");
        }
    }

    private static HceException respuestaNoValida() {
        return new HceException(502, "La respuesta de la HCE no es válida");
    }

}
