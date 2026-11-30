package incidencia;

import static org.junit.jupiter.api.Assertions.*;

import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDateTime;

import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import cita.Cita;
import cita.CitasRepositorioMemoria;
import cita.ServiciosCitasPrueba;
import cita.EstadoCita;
import cita.IdentidadPacienteMemoria;

class IncidenciasPacienteServidorHttpTest {

    private HttpServer servidor;
    private String url;
    private CitasRepositorioMemoria citas;
    private IncidenciasPacienteRepositorioMemoria repositorio;

    private final HttpClient cliente = HttpClient.newHttpClient();

    @BeforeEach
    void preparar() throws Exception {

        citas = new CitasRepositorioMemoria();
        repositorio = new IncidenciasPacienteRepositorioMemoria();

        IdentidadPacienteMemoria identidad =
                new IdentidadPacienteMemoria();

        identidad.vincular("paciente1", 10L);

        IncidenciasPacienteService servicio =
                new IncidenciasPacienteServiceImpl(
                        repositorio,
                        identidad,
                        ServiciosCitasPrueba.citas(citas, identidad));

        servidor = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0);

        IncidenciasPacienteServidorHttp.registrar(
                servidor, servicio);

        servidor.start();

        url = "http://127.0.0.1:"
                + servidor.getAddress().getPort();
    }

    private Cita crearCita(long pacienteId) {

        Cita cita = new Cita();
        cita.setPacienteId(pacienteId);
        cita.setMedicoId(20L);
        cita.setTipoPruebaId(30L);
        cita.setFechaHora(
                LocalDateTime.of(2026, 12, 1, 10, 0));
        cita.setEstado(EstadoCita.PROGRAMADA);

        return citas.guardar(cita);
    }

    private HttpResponse<String> pedir(
            String metodo,
            String ruta,
            String cuerpo,
            String usuario,
            String rol) throws Exception {

        var peticion = HttpRequest.newBuilder(
                URI.create(url + ruta));

        if (usuario != null) {
            peticion.header("X-Usuario", usuario);
        }

        if (rol != null) {
            peticion.header("X-Rol", rol);
        }

        if (metodo.equals("POST")) {
            peticion.POST(
                    HttpRequest.BodyPublishers.ofString(cuerpo));
        } else {
            peticion.method(
                    metodo,
                    HttpRequest.BodyPublishers.noBody());
        }

        return cliente.send(
                peticion.build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> comunicar(
            String cuerpo) throws Exception {

        return pedir(
                "POST", "/incidencias-pacientes",
                cuerpo, "paciente1", "PACIENTE");
    }

    @AfterEach
    void cerrar() {

        if (servidor != null) {
            servidor.stop(0);
        }
    }

    @Test
    void registrarIncidenciaPorHttp() throws Exception {

        var respuesta = comunicar(
                "{\"descripcion\":\"Error en la aplicacion\"}");

        assertEquals(201, respuesta.statusCode());

        var json = JsonParser.parseString(
                respuesta.body()).getAsJsonObject();

        assertEquals(1L, json.get("id").getAsLong());
        assertEquals(10L,
                json.get("pacienteId").getAsLong());
        assertEquals("Error en la aplicacion",
                json.get("descripcion").getAsString());

        assertNotNull(LocalDateTime.parse(
                json.get("fechaHora").getAsString()));

        assertTrue(
                repositorio.buscarPorId(1L).isPresent());
    }

    @Test
    void registrarConCitaPropia() throws Exception {

        Cita cita = crearCita(10L);

        var respuesta = comunicar(
                "{\"descripcion\":\"Problema con cita\","
                + "\"citaId\":" + cita.getId() + "}");

        assertEquals(201, respuesta.statusCode());

        var json = JsonParser.parseString(
                respuesta.body()).getAsJsonObject();

        assertEquals(cita.getId().longValue(),
                json.get("citaId").getAsLong());

        assertEquals(EstadoCita.PROGRAMADA,
                citas.buscarPorId(
                        cita.getId()).orElseThrow().getEstado());
    }

    @Test
    void rechazarDescripcionVacia() throws Exception {

        var respuesta = comunicar(
                "{\"descripcion\":\"   \"}");

        assertEquals(400, respuesta.statusCode());
    }

    @Test
    void rechazarDescripcionAusente() throws Exception {

        var respuesta = comunicar("{}");

        assertEquals(400, respuesta.statusCode());
    }

    @Test
    void rechazarJsonInvalido() throws Exception {

        var respuesta = comunicar("esto no es JSON");

        assertEquals(400, respuesta.statusCode());
    }

    @Test
    void rechazarPacienteIdEnviado() throws Exception {

        var respuesta = comunicar(
                "{\"descripcion\":\"Problema\","
                + "\"pacienteId\":20}");

        assertEquals(400, respuesta.statusCode());
    }

    @Test
    void rechazarCitaIdInvalido() throws Exception {

        var respuesta = comunicar(
                "{\"descripcion\":\"Problema\","
                + "\"citaId\":-1}");

        assertEquals(400, respuesta.statusCode());

        var texto = comunicar(
                "{\"descripcion\":\"Problema\","
                + "\"citaId\":\"abc\"}");

        assertEquals(400, texto.statusCode());
    }

    @Test
    void rechazarCitaAjena() throws Exception {

        Cita ajena = crearCita(20L);

        var respuesta = comunicar(
                "{\"descripcion\":\"Problema\","
                + "\"citaId\":" + ajena.getId() + "}");

        assertEquals(404, respuesta.statusCode());
    }

    @Test
    void rechazarCitaInexistente() throws Exception {

        var respuesta = comunicar(
                "{\"descripcion\":\"Problema\","
                + "\"citaId\":999}");

        assertEquals(404, respuesta.statusCode());
    }

    @Test
    void rechazarRolMedico() throws Exception {

        var respuesta = pedir(
                "POST", "/incidencias-pacientes",
                "{\"descripcion\":\"Problema\"}",
                "medico1", "MEDICO");

        assertEquals(403, respuesta.statusCode());
    }

    @Test
    void rechazarUsuarioSinCabeceras() throws Exception {

        var respuesta = pedir(
                "POST", "/incidencias-pacientes",
                "{\"descripcion\":\"Problema\"}",
                null, null);

        assertEquals(403, respuesta.statusCode());
    }

    @Test
    void rechazarPacienteNoVinculado() throws Exception {

        var respuesta = pedir(
                "POST", "/incidencias-pacientes",
                "{\"descripcion\":\"Problema\"}",
                "desconocido", "PACIENTE");

        assertEquals(403, respuesta.statusCode());
    }

    @Test
    void rechazarMetodoIncorrecto() throws Exception {

        var respuesta = pedir(
                "GET", "/incidencias-pacientes",
                "", "paciente1", "PACIENTE");

        assertEquals(405, respuesta.statusCode());
    }

    @Test
    void rechazarRutaDesconocida() throws Exception {

        var respuesta = pedir(
                "POST", "/incidencias-pacientes/otro",
                "{\"descripcion\":\"Problema\"}",
                "paciente1", "PACIENTE");

        assertEquals(404, respuesta.statusCode());
    }
}
