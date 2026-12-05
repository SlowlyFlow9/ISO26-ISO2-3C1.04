package solicitud;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDateTime;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;

class EstadisticasSolicitudesServidorHttpTest {

    private static final String RUTA = "/estadisticas/solicitudes";

    private HttpServer servidor;
    private SolicitudesRepositorioMemoria repositorio;

    private final HttpClient cliente = HttpClient.newHttpClient();

    @BeforeEach
    void preparar() throws Exception {
        repositorio = new SolicitudesRepositorioMemoria();
        servidor = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0);
        EstadisticasSolicitudesServidorHttp.registrar(
                servidor,
                new EstadisticasSolicitudesServiceImpl(repositorio));
        servidor.start();
    }

    @AfterEach
    void cerrar() {
        if (servidor != null) {
            servidor.stop(0);
        }
    }

    private HttpResponse<String> pedir(
            String ruta,
            String metodo,
            String rol,
            String medicoId) throws Exception {
        HttpRequest.Builder peticion = HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:"
                        + servidor.getAddress().getPort() + ruta));
        if (rol != null) {
            peticion.header("X-Rol", rol);
        }
        peticion.header("X-Usuario", "usuario");
        if (medicoId != null) {
            peticion.header("X-Medico-Id", medicoId);
        }
        peticion.method(metodo, HttpRequest.BodyPublishers.noBody());
        return cliente.send(
                peticion.build(), HttpResponse.BodyHandlers.ofString());
    }

    private void guardar(long medicoId, long tipoId) {
        repositorio.guardar(new SolicitudPrueba(
                0, 10, medicoId, tipoId,
                "Indicación", "Justificación", Prioridad.URGENTE,
                LocalDateTime.of(2026, 12, 2, 10, 0),
                EstadoSolicitud.PENDIENTE_CITACION));
    }

    @Test
    void devuelveEstadisticasDelMedicoAutorizado()
            throws Exception {
        guardar(1, 5);
        guardar(1, 5);
        guardar(2, 7);

        HttpResponse<String> respuesta = pedir(
                RUTA, "GET", "MEDICO", "1");

        assertEquals(200, respuesta.statusCode());
        var json = JsonParser.parseString(
                respuesta.body()).getAsJsonObject();
        assertEquals(2, json.get("totalSolicitudes").getAsLong());
        assertEquals(1, json.getAsJsonArray("porEstado").size());
        assertEquals("PENDIENTE_CITACION",
                json.getAsJsonArray("porEstado").get(0)
                        .getAsJsonObject().get("estado").getAsString());
        assertEquals(1, json.getAsJsonArray("porTipoPrueba").size());
        assertEquals(5, json.getAsJsonArray("porTipoPrueba").get(0)
                .getAsJsonObject().get("tipoPruebaId").getAsLong());
    }

    @Test
    void permiteConsultaSinFiltroDeFechas()
            throws Exception {
        guardar(1, 5);

        assertEquals(200, pedir(
                RUTA, "GET", "MEDICO", "1").statusCode());
    }

    @Test
    void aplicaFiltroDeFechasEnLaRutaHttp()
            throws Exception {
        guardar(1, 5);
        repositorio.guardar(new SolicitudPrueba(
                0, 10, 1, 5,
                "Indicación", "Justificación", Prioridad.URGENTE,
                LocalDateTime.of(2026, 12, 4, 10, 0),
                EstadoSolicitud.CITADA));

        HttpResponse<String> respuesta = pedir(
                RUTA + "?desde=2026-12-01&hasta=2026-12-03",
                "GET", "MEDICO", "1");

        assertEquals(200, respuesta.statusCode());
        assertEquals(1, JsonParser.parseString(
                respuesta.body()).getAsJsonObject()
                .get("totalSolicitudes").getAsLong());
    }

    @Test
    void rechazaRolesYSinIdentidadMedica()
            throws Exception {
        assertEquals(403, pedir(
                RUTA, "GET", "ADMINISTRADOR", "1").statusCode());
        assertEquals(403, pedir(
                RUTA, "GET", "MEDICO", null).statusCode());
        assertEquals(403, pedir(
                RUTA, "GET", "MEDICO", "no-numero").statusCode());
    }

    @Test
    void validaParametrosDeFecha()
            throws Exception {
        assertEquals(400, pedir(
                RUTA + "?desde=2026-12-01",
                "GET", "MEDICO", "1").statusCode());
        assertEquals(400, pedir(
                RUTA + "?desde=invalida&hasta=2026-12-03",
                "GET", "MEDICO", "1").statusCode());
        assertEquals(400, pedir(
                RUTA + "?desde=2026-12-03&hasta=2026-12-01",
                "GET", "MEDICO", "1").statusCode());
    }

    @Test
    void rechazaMetodoYRutaNoReconocidos()
            throws Exception {
        assertEquals(405, pedir(
                RUTA, "POST", "MEDICO", "1").statusCode());
        assertEquals(404, pedir(
                RUTA + "/otra", "GET", "MEDICO", "1").statusCode());
    }
}
