package reporte;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.LocalTime;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;

import agenda.AgendaMedica;
import agenda.AgendasRepositorioMemoria;
import agenda.HuecoAgenda;
import agenda.HuecosAgendaRepositorioMemoria;
import cita.Cita;
import cita.CitasRepositorioMemoria;
import cita.EstadoCita;

class OcupacionAgendasServidorHttpTest {

    private static final String RUTA =
            "/reportes/ocupacion-agendas";

    private HttpServer servidor;
    private AgendasRepositorioMemoria agendas;
    private HuecosAgendaRepositorioMemoria huecos;
    private CitasRepositorioMemoria citas;
    private final HttpClient cliente = HttpClient.newHttpClient();

    @BeforeEach
    void preparar() throws Exception {
        agendas = new AgendasRepositorioMemoria();
        huecos = new HuecosAgendaRepositorioMemoria();
        citas = new CitasRepositorioMemoria();

        servidor = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0);
        OcupacionAgendasServidorHttp.registrar(
                servidor,
                new OcupacionAgendasServiceImpl(
                        agendas, huecos, citas));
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

    private AgendaMedica crearAgenda() {
        AgendaMedica agenda = new AgendaMedica();
        agenda.setMedicoId(12);
        agenda.setFecha(LocalDate.of(2026, 12, 2));
        agenda.setHoraInicio(LocalTime.of(8, 0));
        agenda.setHoraFin(LocalTime.of(10, 0));
        return agendas.guardar(agenda);
    }

    private HuecoAgenda crearHueco(
            long agendaId, boolean bloqueado) {
        HuecoAgenda hueco = new HuecoAgenda();
        hueco.setAgendaId(agendaId);
        hueco.setHoraInicio(LocalTime.of(8, 0));
        hueco.setHoraFin(LocalTime.of(9, 0));
        hueco.setBloqueado(bloqueado);
        return huecos.guardar(hueco);
    }

    @Test
    void devuelveInformeConFiltrosYPorcentaje()
            throws Exception {
        AgendaMedica agenda = crearAgenda();
        HuecoAgenda ocupado = crearHueco(agenda.getId(), false);
        crearHueco(agenda.getId(), true);
        Cita cita = new Cita();
        cita.setHuecoId(ocupado.getId());
        cita.setEstado(EstadoCita.CONFIRMADA);
        citas.guardar(cita);

        var respuesta = pedir(
                RUTA + "?desde=2026-12-01&hasta=2026-12-03"
                        + "&medicoId=12&agendaId=" + agenda.getId(),
                "GET", "PERSONAL_ADMINISTRATIVO", "admin");

        assertEquals(200, respuesta.statusCode());
        var json = JsonParser.parseString(respuesta.body())
                .getAsJsonObject();
        assertEquals("2026-12-01",
                json.get("desde").getAsString());
        assertEquals("2026-12-03",
                json.get("hasta").getAsString());
        var fila = json.getAsJsonArray("agendas")
                .get(0).getAsJsonObject();
        assertEquals(agenda.getId(),
                fila.get("agendaId").getAsLong());
        assertEquals(1, fila.get("huecosOcupados").getAsLong());
        assertEquals(1, fila.get("capacidad").getAsLong());
        assertEquals(100.0,
                fila.get("porcentajeOcupacion").getAsDouble());
    }

    @Test
    void respondeVacioSiNoHayResultados()
            throws Exception {
        var respuesta = pedir(
                RUTA + "?desde=2026-12-01&hasta=2026-12-03",
                "GET", "PERSONAL_ADMINISTRATIVO", "admin");

        assertEquals(200, respuesta.statusCode());
        var json = JsonParser.parseString(respuesta.body())
                .getAsJsonObject();
        assertEquals(0, json.getAsJsonArray("agendas").size());
    }

    @Test
    void agendaSinCapacidadDevuelvePorcentajeNulo()
            throws Exception {
        AgendaMedica agenda = crearAgenda();
        crearHueco(agenda.getId(), true);

        var respuesta = pedir(
                RUTA + "?desde=2026-12-01&hasta=2026-12-03",
                "GET", "PERSONAL_ADMINISTRATIVO", "admin");

        var fila = JsonParser.parseString(respuesta.body())
                .getAsJsonObject()
                .getAsJsonArray("agendas")
                .get(0).getAsJsonObject();
        assertFalse(fila.has("porcentajeOcupacion"));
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
        assertEquals(403, pedir(
                RUTA + "?desde=2026-12-01&hasta=2026-12-03",
                "GET", "NO_EXISTE", "usuario").statusCode());
    }

    @Test
    void rechazaFechasYFiltrosInvalidos()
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
                        + "&medicoId=no",
                "GET", "PERSONAL_ADMINISTRATIVO", "admin")
                .statusCode());
        assertEquals(400, pedir(
                RUTA + "?desde=2026-12-01&hasta=2026-12-03"
                        + "&agendaId=0",
                "GET", "PERSONAL_ADMINISTRATIVO", "admin")
                .statusCode());
        assertEquals(400, pedir(
                RUTA + "?desde=2026-12-01&hasta=2026-12-03"
                        + "&otro=1",
                "GET", "PERSONAL_ADMINISTRATIVO", "admin")
                .statusCode());
        assertEquals(400, pedir(
                RUTA + "?desde=2026-12-01&hasta=2026-12-03"
                        + "&desde=2026-11-30",
                "GET", "PERSONAL_ADMINISTRATIVO", "admin")
                .statusCode());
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
        assertFalse(pedir(
                RUTA + "?desde=2026-12-01&hasta=2026-12-03",
                "GET", "PERSONAL_ADMINISTRATIVO", "admin")
                .body().isBlank());
    }
}
