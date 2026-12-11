package solicitud;

import static org.junit.jupiter.api.Assertions.*;

import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDateTime;
import java.util.List;

import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import cita.Cita;
import cita.CitasRepositorioMemoria;
import cita.EstadoCita;
import cita.IdentidadPacienteMemoria;
import cita.ServiciosCitasPrueba;
import paciente.Usuario;

/**
 * CU09: Pruebas HTTP de GET /seguimientos.
 */
class SeguimientosServidorHttpTest {

    private HttpServer servidor;
    private String url;
    private SolicitudesRepositorioMemoria repositorio;
    private CitasRepositorioMemoria citas;

    private final HttpClient cliente = HttpClient.newHttpClient();

    @BeforeEach
    void preparar() throws Exception {

        repositorio = new SolicitudesRepositorioMemoria();
        IdentidadPacienteMemoria identidad = new IdentidadPacienteMemoria();
        identidad.vincular("paciente1", 10L);

        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        citas = new CitasRepositorioMemoria();
        SeguimientosServidorHttp.registrar(servidor, new SeguimientosServiceImpl(
                repositorio, identidad, ServiciosCitasPrueba.citas(citas, identidad)));
        servidor.start();

        url = "http://127.0.0.1:" + servidor.getAddress().getPort();
    }

    @AfterEach
    void cerrar() {
        servidor.stop(0);
    }

    private HttpResponse<String> pedir(String metodo, String ruta,
            String usuario, String rol) throws Exception {

        var peticion = HttpRequest.newBuilder(URI.create(url + ruta))
                .method(metodo, HttpRequest.BodyPublishers.noBody());

        if (usuario != null) {
            peticion.header("X-Usuario", usuario);
        }
        if (rol != null) {
            peticion.header("X-Rol", rol);
        }

        return cliente.send(peticion.build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void devuelveLosSeguimientosDelPaciente() throws Exception {

        SolicitudPrueba seguimiento = SeguimientosServiceImplTest.guardar(repositorio, 10L, true,
                EstadoSolicitud.PENDIENTE_CITACION, LocalDateTime.of(2026, 11, 1, 9, 0));
        SeguimientosServiceImplTest.guardar(repositorio, 10L, false,
                EstadoSolicitud.PENDIENTE_CITACION, LocalDateTime.of(2026, 11, 1, 9, 0));

        var respuesta = pedir("GET", "/seguimientos", "paciente1", "PACIENTE");

        assertEquals(200, respuesta.statusCode());

        var lista = JsonParser.parseString(respuesta.body()).getAsJsonArray();
        assertEquals(1, lista.size());

        var json = lista.get(0).getAsJsonObject();
        assertEquals(seguimiento.getId(), json.get("id").getAsLong());
        assertEquals(3, json.get("intervalo").getAsInt());
        assertEquals("MESES", json.get("unidad").getAsString());
        assertEquals(4, json.get("numeroRepeticiones").getAsInt());
        assertEquals("2026-11-01T09:00", json.get("fechaSolicitud").getAsString());
    }

    @Test
    void sinPermiso() throws Exception {

        for (List<String> cabeceras : List.of(
                List.of("medico1", "MEDICO"),
                List.of("otro", "PACIENTE"),
                List.of("paciente1", "NO_EXISTE"))) {

            var respuesta = pedir("GET", "/seguimientos", cabeceras.get(0), cabeceras.get(1));

            assertEquals(403, respuesta.statusCode());
            assertEquals("SIN_PERMISO",
                    JsonParser.parseString(respuesta.body())
                            .getAsJsonObject().get("error").getAsString());
        }

        assertEquals(403, pedir("GET", "/seguimientos", null, null).statusCode());
    }

    @Test
    void metodoNoPermitidoYRutaDesconocida() throws Exception {

        assertEquals(405, pedir("POST", "/seguimientos", "paciente1", "PACIENTE").statusCode());
        assertEquals(404, pedir("GET", "/seguimientos/1", "paciente1", "PACIENTE").statusCode());
    }

    @Test
    void errorInterno() throws Exception {

        servidor.stop(0);
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        SeguimientosServidorHttp.registrar(servidor, new ServicioQueFalla());
        servidor.start();
        url = "http://127.0.0.1:" + servidor.getAddress().getPort();

        assertEquals(500, pedir("GET", "/seguimientos", "paciente1", "PACIENTE").statusCode());
    }

    @Test
    void parametrosObligatorios() {

        assertThrows(IllegalArgumentException.class,
                () -> SeguimientosServidorHttp.registrar(null, new ServicioQueFalla()));
        assertThrows(IllegalArgumentException.class,
                () -> SeguimientosServidorHttp.registrar(servidor, null));
    }

    @Test
    void devuelveLasRevisionesDelPaciente() throws Exception {

        SolicitudPrueba seguimiento = SeguimientosServiceImplTest.guardar(repositorio, 10L, true,
                EstadoSolicitud.CITADA, LocalDateTime.of(2026, 11, 1, 9, 0));

        Cita cita = new Cita();
        cita.setPacienteId(10L);
        cita.setTipoPruebaId(30L);
        cita.setFechaHora(LocalDateTime.of(2026, 12, 10, 9, 30));
        cita.setEstado(EstadoCita.PROGRAMADA);
        cita.setSolicitudId(seguimiento.getId());
        citas.guardar(cita);

        var respuesta = pedir("GET", "/seguimientos/revisiones", "paciente1", "PACIENTE");

        assertEquals(200, respuesta.statusCode());

        var lista = JsonParser.parseString(respuesta.body()).getAsJsonArray();
        assertEquals(4, lista.size());

        var primera = lista.get(0).getAsJsonObject();
        assertEquals("CITADA", primera.get("estado").getAsString());
        assertEquals("2026-12-10T09:30", primera.get("fechaPrevista").getAsString());

        var segunda = lista.get(1).getAsJsonObject();
        assertEquals(2, segunda.get("numero").getAsInt());
        assertEquals(4, segunda.get("total").getAsInt());
        assertEquals("PREVISTA", segunda.get("estado").getAsString());
        assertEquals("2027-03-10T09:30", segunda.get("fechaPrevista").getAsString());

        assertEquals(403, pedir("GET", "/seguimientos/revisiones", "medico1", "MEDICO").statusCode());
        assertEquals(405, pedir("POST", "/seguimientos/revisiones", "paciente1", "PACIENTE").statusCode());
    }

    private static class ServicioQueFalla implements SeguimientosService {

        @Override
        public List<SolicitudPrueba> listarMisSeguimientos(Usuario usuario) {
            throw new IllegalStateException("fallo");
        }

        @Override
        public List<RevisionPeriodica> listarMisRevisiones(Usuario usuario) {
            throw new IllegalStateException("fallo");
        }
    }
}
