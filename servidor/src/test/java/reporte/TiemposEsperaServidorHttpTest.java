package reporte;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

import cita.Cita;
import cita.CitasRepositorioMemoria;
import cita.EstadoCita;
import paciente.Rol;
import solicitud.EstadoSolicitud;
import solicitud.Prioridad;
import solicitud.SolicitudPrueba;
import solicitud.SolicitudesRepositorioMemoria;

class TiemposEsperaServidorHttpTest {

    private static final String RUTA =
            "/reportes/tiempos-espera";

    private HttpServer servidor;
    private SolicitudesRepositorioMemoria solicitudes;
    private CitasRepositorioMemoria citas;
    private final HttpClient cliente = HttpClient.newHttpClient();

    @BeforeEach
    void preparar() throws Exception {
        solicitudes = new SolicitudesRepositorioMemoria();
        citas = new CitasRepositorioMemoria();

        servidor = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0);
        TiemposEsperaServidorHttp.registrar(
                servidor,
                new TiemposEsperaServiceImpl(solicitudes, citas));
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
            String usuario) throws Exception {
        HttpRequest.Builder peticion = HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:"
                        + servidor.getAddress().getPort() + ruta));
        if (usuario != null) {
            peticion.header("X-Usuario", usuario);
        }
        if (rol != null) {
            peticion.header("X-Rol", rol);
        }
        peticion.method(metodo, HttpRequest.BodyPublishers.noBody());
        return cliente.send(
                peticion.build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private SolicitudPrueba crearSolicitud(
            long id,
            long tipoPruebaId,
            Prioridad prioridad,
            LocalDateTime fecha,
            EstadoSolicitud estado) {
        return solicitudes.guardar(new SolicitudPrueba(
                id, 100, 200, tipoPruebaId,
                "indicacion", "justificacion",
                prioridad, fecha, estado));
    }

    @Test
    void devuelveGruposDeEsperaConFiltros()
            throws Exception {
        SolicitudPrueba solicitud = crearSolicitud(
                1, 7, Prioridad.URGENTE,
                LocalDateTime.of(2026, 12, 1, 8, 0),
                EstadoSolicitud.CITADA);
        Cita cita = new Cita();
        cita.setSolicitudId(solicitud.getId());
        cita.setFechaHora(LocalDateTime.of(2026, 12, 2, 8, 0));
        cita.setEstado(EstadoCita.CONFIRMADA);
        citas.guardar(cita);

        var respuesta = pedir(
                RUTA + "?desde=2026-12-01&hasta=2026-12-03"
                        + "&tipoPruebaId=7&prioridad=URGENTE",
                "GET", "PERSONAL_ADMINISTRATIVO", "admin");

        assertEquals(200, respuesta.statusCode());
        var json = JsonParser.parseString(respuesta.body())
                .getAsJsonObject();
        assertEquals("2026-12-01",
                json.get("desde").getAsString());
        assertEquals("2026-12-03",
                json.get("hasta").getAsString());
        var grupo = json.getAsJsonArray("grupos")
                .get(0).getAsJsonObject();
        assertEquals(7, grupo.get("tipoPruebaId").getAsLong());
        assertEquals("URGENTE",
                grupo.get("prioridad").getAsString());
        assertEquals(1,
                grupo.get("solicitudesConCita").getAsLong());
        assertEquals(1.0,
                grupo.get("mediaDiasConCita").getAsDouble());
        assertFalse(grupo.has("mediaDiasPendientes"));
    }

    @Test
    void devuelveVacioSiNoHaySolicitudes()
            throws Exception {
        var respuesta = pedir(
                RUTA + "?desde=2026-12-01&hasta=2026-12-03",
                "GET", "PERSONAL_ADMINISTRATIVO", "admin");

        assertEquals(200, respuesta.statusCode());
        assertEquals(0, JsonParser.parseString(respuesta.body())
                .getAsJsonObject().getAsJsonArray("grupos").size());
    }

    @Test
    void rechazaSolicitantesSinPermiso()
            throws Exception {
        assertEquals(403, pedir(
                RUTA + "?desde=2026-12-01&hasta=2026-12-03",
                "GET", "MEDICO", "medico").statusCode());
        assertEquals(403, pedir(
                RUTA + "?desde=2026-12-01&hasta=2026-12-03",
                "GET", "PERSONAL_ADMINISTRATIVO", null)
                .statusCode());
        assertEquals(403, pedir(
                RUTA + "?desde=2026-12-01&hasta=2026-12-03",
                "GET", null, "admin").statusCode());
    }

    @Test
    void rechazaParametrosInvalidos()
            throws Exception {
        assertEquals(400, pedir(
                RUTA + "?desde=incorrecta&hasta=2026-12-03",
                "GET", "PERSONAL_ADMINISTRATIVO", "admin")
                .statusCode());
        assertEquals(400, pedir(
                RUTA + "?desde=2026-12-03&hasta=2026-12-01",
                "GET", "PERSONAL_ADMINISTRATIVO", "admin")
                .statusCode());
        assertEquals(400, pedir(
                RUTA + "?desde=2026-12-01",
                "GET", "PERSONAL_ADMINISTRATIVO", "admin")
                .statusCode());
        assertEquals(400, pedir(
                RUTA + "?desde=2026-12-01&hasta=2026-12-03"
                        + "&tipoPruebaId=0",
                "GET", "PERSONAL_ADMINISTRATIVO", "admin")
                .statusCode());
        assertEquals(400, pedir(
                RUTA + "?desde=2026-12-01&hasta=2026-12-03"
                        + "&prioridad=INEXISTENTE",
                "GET", "PERSONAL_ADMINISTRATIVO", "admin")
                .statusCode());
        assertEquals(400, pedir(
                RUTA + "?desde=2026-12-01&hasta=2026-12-03"
                        + "&otro=1",
                "GET", "PERSONAL_ADMINISTRATIVO", "admin")
                .statusCode());
        assertTrue(pedir(
                RUTA + "?desde=2026-12-01&hasta=2026-12-03"
                        + "&desde=2026-11-30",
                "GET", "PERSONAL_ADMINISTRATIVO", "admin")
                .body().contains("DATOS_INVALIDOS"));
    }

    @Test
    void rechazaMetodoYRutaIncorrectos()
            throws Exception {
        assertEquals(405, pedir(
                RUTA + "?desde=2026-12-01&hasta=2026-12-03",
                "POST", "PERSONAL_ADMINISTRATIVO", "admin")
                .statusCode());
        assertEquals(404, pedir(
                RUTA + "/otra?desde=2026-12-01&hasta=2026-12-03",
                "GET", "PERSONAL_ADMINISTRATIVO", "admin")
                .statusCode());
    }
}
