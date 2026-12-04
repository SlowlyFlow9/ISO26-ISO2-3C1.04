package encuesta;

import static org.junit.jupiter.api.Assertions.*;

import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDateTime;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import cita.Cita;
import cita.CitasRepositorioMemoria;
import cita.EstadoCita;
import cita.IdentidadPacienteMemoria;
import cita.ServiciosCitasPrueba;

class EncuestasServidorHttpTest {

    private HttpServer servidor;
    private String url;
    private CitasRepositorioMemoria citas;
    private EncuestasRepositorioMemoria repositorio;

    private final HttpClient cliente = HttpClient.newHttpClient();

    @BeforeEach
    void preparar() throws Exception {

        citas = new CitasRepositorioMemoria();
        repositorio = new EncuestasRepositorioMemoria();

        IdentidadPacienteMemoria identidad = new IdentidadPacienteMemoria();
        identidad.vincular("paciente1", 10L);

        EncuestasService servicio = new EncuestasServiceImpl(
                repositorio, identidad, ServiciosCitasPrueba.citas(citas, identidad));

        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        EncuestasServidorHttp.registrar(servidor, servicio);
        servidor.start();

        url = "http://127.0.0.1:" + servidor.getAddress().getPort();
    }

    @AfterEach
    void parar() {
        servidor.stop(0);
    }

    private Cita crearCita(long pacienteId, EstadoCita estado) {

        Cita cita = new Cita();
        cita.setPacienteId(pacienteId);
        cita.setMedicoId(20L);
        cita.setTipoPruebaId(30L);
        cita.setFechaHora(LocalDateTime.of(2026, 11, 20, 10, 0));
        cita.setEstado(estado);

        return citas.guardar(cita);
    }

    private HttpResponse<String> pedir(String metodo, String ruta, String cuerpo,
            String usuario, String rol) throws Exception {

        var peticion = HttpRequest.newBuilder(URI.create(url + ruta));

        if (usuario != null) {
            peticion.header("X-Usuario", usuario);
        }
        if (rol != null) {
            peticion.header("X-Rol", rol);
        }

        peticion.method(metodo, cuerpo == null
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(cuerpo));

        return cliente.send(peticion.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> responder(String cuerpo) throws Exception {
        return pedir("POST", "/encuestas", cuerpo, "paciente1", "PACIENTE");
    }

    private static String codigoError(HttpResponse<String> respuesta) {
        return JsonParser.parseString(respuesta.body()).getAsJsonObject().get("error").getAsString();
    }

    // ---- registro

    @Test
    void registrarExigeServidorYServicio() {
        assertThrows(IllegalArgumentException.class,
                () -> EncuestasServidorHttp.registrar(null, null));
        assertThrows(IllegalArgumentException.class,
                () -> EncuestasServidorHttp.registrar(servidor, null));
    }

    // ---- GET /encuestas/pendientes

    @Test
    void pendientesDevuelveLasCitasRealizadasSinEncuesta() throws Exception {

        Cita realizada = crearCita(10L, EstadoCita.REALIZADA);
        crearCita(10L, EstadoCita.PROGRAMADA);

        var respuesta = pedir("GET", "/encuestas/pendientes", null, "paciente1", "PACIENTE");

        assertEquals(200, respuesta.statusCode());
        JsonArray lista = JsonParser.parseString(respuesta.body()).getAsJsonArray();
        assertEquals(1, lista.size());
        JsonObject cita = lista.get(0).getAsJsonObject();
        assertEquals(realizada.getId(), cita.get("id").getAsLong());
        assertEquals("2026-11-20T10:00", cita.get("fechaHora").getAsString());
    }

    @Test
    void pendientesConOtroRolDevuelve403() throws Exception {

        var respuesta = pedir("GET", "/encuestas/pendientes", null, "medico1", "MEDICO");

        assertEquals(403, respuesta.statusCode());
        assertEquals("SIN_PERMISO", codigoError(respuesta));
    }

    @Test
    void pendientesSinCabecerasDevuelve403() throws Exception {
        assertEquals(403, pedir("GET", "/encuestas/pendientes", null, null, null).statusCode());
    }

    @Test
    void pendientesConRolDesconocidoDevuelve403() throws Exception {
        assertEquals(403,
                pedir("GET", "/encuestas/pendientes", null, "x", "INVENTADO").statusCode());
    }

    @Test
    void pendientesConMetodoIncorrectoDevuelve405() throws Exception {
        assertEquals(405,
                pedir("POST", "/encuestas/pendientes", "{}", "paciente1", "PACIENTE").statusCode());
    }

    // ---- POST /encuestas

    @Test
    void responderDevuelve201ConLaEncuesta() throws Exception {

        Cita cita = crearCita(10L, EstadoCita.REALIZADA);

        var respuesta = responder("{\"citaId\":" + cita.getId()
                + ",\"puntuacion\":5,\"comentario\":\"Todo bien\"}");

        assertEquals(201, respuesta.statusCode());
        JsonObject json = JsonParser.parseString(respuesta.body()).getAsJsonObject();
        assertEquals(cita.getId(), json.get("citaId").getAsLong());
        assertEquals(10L, json.get("pacienteId").getAsLong());
        assertEquals(5, json.get("puntuacion").getAsInt());
        assertEquals("Todo bien", json.get("comentario").getAsString());
        assertTrue(json.has("fechaHora"));
    }

    @Test
    void responderSinComentarioDevuelve201() throws Exception {

        Cita cita = crearCita(10L, EstadoCita.REALIZADA);

        assertEquals(201, responder("{\"citaId\":" + cita.getId()
                + ",\"puntuacion\":3,\"comentario\":null}").statusCode());
    }

    @Test
    void trasResponderLaCitaDejaDeEstarPendiente() throws Exception {

        Cita cita = crearCita(10L, EstadoCita.REALIZADA);

        responder("{\"citaId\":" + cita.getId() + ",\"puntuacion\":4}");

        var respuesta = pedir("GET", "/encuestas/pendientes", null, "paciente1", "PACIENTE");
        assertEquals(0, JsonParser.parseString(respuesta.body()).getAsJsonArray().size());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"citaId\":%d,\"puntuacion\":0}",
            "{\"citaId\":%d,\"puntuacion\":6}",
            "{\"citaId\":%d,\"puntuacion\":3.5}",
            "{\"citaId\":%d,\"puntuacion\":\"cinco\"}",
            "{\"citaId\":%d}",
            "{\"citaId\":%d,\"puntuacion\":4,\"comentario\":5}",
            "{\"citaId\":%d,\"puntuacion\":4,\"pacienteId\":99}",
            "{\"citaId\":%d,\"puntuacion\":4,\"id\":1}",
            "[%d]",
            "no es json %d"
    })
    void datosNoValidosDevuelven400(String plantilla) throws Exception {

        Cita cita = crearCita(10L, EstadoCita.REALIZADA);

        var respuesta = responder(String.format(plantilla, cita.getId()));

        assertEquals(400, respuesta.statusCode());
        assertEquals("DATOS_INVALIDOS", codigoError(respuesta));
        assertFalse(repositorio.existePorCita(cita.getId()));
    }

    @Test
    void comentarioDemasiadoLargoDevuelve400() throws Exception {

        Cita cita = crearCita(10L, EstadoCita.REALIZADA);

        assertEquals(400, responder("{\"citaId\":" + cita.getId()
                + ",\"puntuacion\":4,\"comentario\":\"" + "a".repeat(501) + "\"}").statusCode());
    }

    @Test
    void sinCitaDevuelve400() throws Exception {
        assertEquals(400, responder("{\"puntuacion\":4}").statusCode());
    }

    @Test
    void citaInexistenteDevuelve404() throws Exception {

        var respuesta = responder("{\"citaId\":999,\"puntuacion\":4}");

        assertEquals(404, respuesta.statusCode());
        assertEquals("NO_ENCONTRADA", codigoError(respuesta));
    }

    @Test
    void citaDeOtroPacienteDevuelve404() throws Exception {

        Cita ajena = crearCita(11L, EstadoCita.REALIZADA);

        assertEquals(404,
                responder("{\"citaId\":" + ajena.getId() + ",\"puntuacion\":4}").statusCode());
    }

    @Test
    void citaNoRealizadaDevuelve409() throws Exception {

        Cita cita = crearCita(10L, EstadoCita.CONFIRMADA);

        var respuesta = responder("{\"citaId\":" + cita.getId() + ",\"puntuacion\":4}");

        assertEquals(409, respuesta.statusCode());
        assertEquals("NO_VALORABLE", codigoError(respuesta));
    }

    @Test
    void citaYaValoradaDevuelve409() throws Exception {

        Cita cita = crearCita(10L, EstadoCita.REALIZADA);
        String cuerpo = "{\"citaId\":" + cita.getId() + ",\"puntuacion\":4}";

        assertEquals(201, responder(cuerpo).statusCode());
        assertEquals(409, responder(cuerpo).statusCode());
    }

    @Test
    void responderConOtroRolDevuelve403() throws Exception {

        Cita cita = crearCita(10L, EstadoCita.REALIZADA);

        var respuesta = pedir("POST", "/encuestas",
                "{\"citaId\":" + cita.getId() + ",\"puntuacion\":4}", "admin", "ADMINISTRADOR");

        assertEquals(403, respuesta.statusCode());
        assertFalse(repositorio.existePorCita(cita.getId()));
    }

    @Test
    void pacienteSinVincularDevuelve403() throws Exception {

        Cita cita = crearCita(10L, EstadoCita.REALIZADA);

        assertEquals(403, pedir("POST", "/encuestas",
                "{\"citaId\":" + cita.getId() + ",\"puntuacion\":4}",
                "desconocido", "PACIENTE").statusCode());
    }

    @Test
    void responderConMetodoIncorrectoDevuelve405() throws Exception {
        assertEquals(405, pedir("GET", "/encuestas", null, "paciente1", "PACIENTE").statusCode());
        assertEquals(405, pedir("DELETE", "/encuestas", null, "paciente1", "PACIENTE").statusCode());
    }

    @Test
    void rutaDesconocidaDevuelve404() throws Exception {
        assertEquals(404,
                pedir("GET", "/encuestas/otra", null, "paciente1", "PACIENTE").statusCode());
    }
}
