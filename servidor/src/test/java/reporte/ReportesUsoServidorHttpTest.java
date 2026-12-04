package reporte;

import static org.junit.jupiter.api.Assertions.*;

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

import informe.InformesRepositorioMemoria;

import solicitud.EstadoSolicitud;
import solicitud.Prioridad;
import solicitud.SolicitudPrueba;
import solicitud.SolicitudesRepositorioMemoria;

class ReportesUsoServidorHttpTest {

    private HttpServer servidor;

    private SolicitudesRepositorioMemoria solicitudes;

    private final HttpClient cliente =
            HttpClient.newHttpClient();

    private static final String RUTA =
            "/reportes/uso?desde=2026-12-01&hasta=2026-12-03";

    @BeforeEach
    void preparar() throws Exception {

        solicitudes = new SolicitudesRepositorioMemoria();

        InformesRepositorioMemoria informes =
                new InformesRepositorioMemoria();

        servidor = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0);

        ReportesUsoServidorHttp.registrar(
                servidor,
                new ReportesUsoServiceImpl(
                        solicitudes, informes));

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
            String usuario)
            throws Exception {

        HttpRequest.Builder peticion =
                HttpRequest.newBuilder(
                        URI.create("http://127.0.0.1:"
                                + servidor.getAddress().getPort()
                                + ruta));

        if (usuario != null) {
            peticion.header("X-Usuario", usuario);
        }

        if (rol != null) {
            peticion.header("X-Rol", rol);
        }

        peticion.method(
                metodo,
                HttpRequest.BodyPublishers.noBody());

        return cliente.send(
                peticion.build(),
                HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void generaReporteVacio()
            throws Exception {

        var respuesta = pedir(
                RUTA, "GET", "ADMINISTRADOR", "admin");

        assertEquals(200, respuesta.statusCode());

        var json = JsonParser.parseString(
                respuesta.body()).getAsJsonObject();

        assertEquals(0, json.get("solicitudes").getAsLong());

        assertEquals(0, json.get("anulaciones").getAsLong());

        assertEquals(0, json.get("informes").getAsLong());

        assertEquals(0,
                json.getAsJsonArray("detalle").size());
    }

    @Test
    void generaReporteConDatos()
            throws Exception {

        solicitudes.guardar(new SolicitudPrueba(
                0,
                1,
                1,
                1,
                "Indicación",
                "Justificación",
                Prioridad.ORDINARIA,
                LocalDateTime.of(
                        2026, 12, 2, 10, 0),
                EstadoSolicitud.PENDIENTE_CITACION));

        var respuesta = pedir(
                RUTA, "GET", "ADMINISTRADOR", "admin");

        assertEquals(200, respuesta.statusCode());

        var json = JsonParser.parseString(
                respuesta.body()).getAsJsonObject();

        assertEquals(1,
                json.get("solicitudes").getAsLong());

        assertEquals("2026-12-01",
                json.get("desde").getAsString());

        assertEquals("2026-12-03",
                json.get("hasta").getAsString());

        var dia = json.getAsJsonArray("detalle")
                .get(0).getAsJsonObject();

        assertEquals("2026-12-02",
                dia.get("fecha").getAsString());

        assertEquals(1,
                dia.get("solicitudes").getAsLong());

        // El reporte no contiene datos personales ni clínicos.
        assertFalse(respuesta.body().contains("pacienteId"));
        assertFalse(respuesta.body().contains("Justificación"));
    }

    @Test
    void rechazaMedico()
            throws Exception {

        assertEquals(403, pedir(
                RUTA, "GET", "MEDICO", "medico")
                .statusCode());
    }

    @Test
    void rechazaPeticionSinRol()
            throws Exception {

        assertEquals(403, pedir(
                RUTA, "GET", null, "admin")
                .statusCode());
    }

    @Test
    void rechazaPeticionSinUsuario()
            throws Exception {

        assertEquals(403, pedir(
                RUTA, "GET", "ADMINISTRADOR", null)
                .statusCode());
    }

    @Test
    void rechazaRolInexistente()
            throws Exception {

        assertEquals(403, pedir(
                RUTA, "GET", "INEXISTENTE", "usuario")
                .statusCode());
    }

    @Test
    void rechazaIntervaloInvertido()
            throws Exception {

        assertEquals(400, pedir(
                "/reportes/uso?desde=2026-12-03&hasta=2026-12-01",
                "GET", "ADMINISTRADOR", "admin")
                .statusCode());
    }

    @Test
    void rechazaFechaInvalida()
            throws Exception {

        assertEquals(400, pedir(
                "/reportes/uso?desde=incorrecta&hasta=2026-12-03",
                "GET", "ADMINISTRADOR", "admin")
                .statusCode());
    }

    @Test
    void rechazaPeticionSinParametros()
            throws Exception {

        assertEquals(400, pedir(
                "/reportes/uso",
                "GET", "ADMINISTRADOR", "admin")
                .statusCode());
    }

    @Test
    void rechazaFechaObligatoriaAusente()
            throws Exception {

        assertEquals(400, pedir(
                "/reportes/uso?desde=2026-12-01",
                "GET", "ADMINISTRADOR", "admin")
                .statusCode());

        assertEquals(400, pedir(
                "/reportes/uso?hasta=2026-12-03",
                "GET", "ADMINISTRADOR", "admin")
                .statusCode());
    }

    @Test
    void rechazaParametroDesconocido()
            throws Exception {

        assertEquals(400, pedir(
                RUTA + "&otro=1",
                "GET", "ADMINISTRADOR", "admin")
                .statusCode());
    }

    @Test
    void rechazaParametroDuplicado()
            throws Exception {

        assertEquals(400, pedir(
                RUTA + "&desde=2026-11-01",
                "GET", "ADMINISTRADOR", "admin")
                .statusCode());
    }

    @Test
    void rechazaParametroSinValor()
            throws Exception {

        assertEquals(400, pedir(
                RUTA + "&incorrecto",
                "GET", "ADMINISTRADOR", "admin")
                .statusCode());
    }

    @Test
    void rechazaMetodoNoPermitido()
            throws Exception {

        assertEquals(405, pedir(
                RUTA, "POST", "ADMINISTRADOR", "admin")
                .statusCode());
    }

    @Test
    void rechazaRutaInexistente()
            throws Exception {

        assertEquals(404, pedir(
                "/reportes/uso/inexistente",
                "GET", "ADMINISTRADOR", "admin")
                .statusCode());
    }
}