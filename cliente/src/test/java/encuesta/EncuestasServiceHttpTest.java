package encuesta;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import cita.CitaNoEncontradaException;
import paciente.Rol;
import paciente.ServicioNoDisponibleException;
import paciente.SinPermisoException;
import paciente.Usuario;

/**
 * CU08 - Pruebas HTTP del cliente de encuestas.
 */
class EncuestasServiceHttpTest {

    private static final Usuario PACIENTE =
            new Usuario("paciente1", Rol.PACIENTE);

    private static final String PENDIENTES =
            "[{\"id\":7,\"pacienteId\":10,\"medicoId\":20,"
            + "\"tipoPruebaId\":30,\"fechaHora\":\"2026-11-20T10:00\","
            + "\"estado\":\"REALIZADA\"}]";

    private static final String ENCUESTA =
            "{\"id\":1,\"pacienteId\":10,\"citaId\":7,\"puntuacion\":4,"
            + "\"comentario\":\"Bien\",\"fechaHora\":\"2026-12-04T12:00\"}";

    private HttpServer servidor;
    private EncuestasServiceHttp servicio;

    private volatile int codigo;
    private volatile String cuerpo;
    private volatile String cuerpoRecibido;
    private volatile String metodoRecibido;
    private volatile String rutaRecibida;
    private volatile String usuarioRecibido;
    private volatile String rolRecibido;

    @BeforeEach
    void preparar() throws Exception {

        servidor = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/encuestas", this::atender);
        servidor.start();

        servicio = new EncuestasServiceHttp(
                "http://127.0.0.1:"
                + servidor.getAddress().getPort() + "/");
    }

    private void atender(HttpExchange peticion) throws IOException {

        metodoRecibido = peticion.getRequestMethod();
        rutaRecibida = peticion.getRequestURI().getPath();
        usuarioRecibido = peticion.getRequestHeaders().getFirst("X-Usuario");
        rolRecibido = peticion.getRequestHeaders().getFirst("X-Rol");
        cuerpoRecibido = new String(
                peticion.getRequestBody().readAllBytes(),
                StandardCharsets.UTF_8);

        byte[] datos = cuerpo.getBytes(StandardCharsets.UTF_8);
        peticion.sendResponseHeaders(codigo, datos.length);

        try (var salida = peticion.getResponseBody()) {
            salida.write(datos);
        }
    }

    @AfterEach
    void cerrar() {
        servidor.stop(0);
    }

    private void responderCon(int codigo, String cuerpo) {
        this.codigo = codigo;
        this.cuerpo = cuerpo;
    }

    @Test
    void listarPendientes() throws Exception {

        responderCon(200, PENDIENTES);

        var pendientes = servicio.listarPendientes(PACIENTE);

        assertEquals("GET", metodoRecibido);
        assertEquals("/encuestas/pendientes", rutaRecibida);
        assertEquals("paciente1", usuarioRecibido);
        assertEquals("PACIENTE", rolRecibido);
        assertEquals(1, pendientes.size());
        assertEquals(7L, pendientes.get(0).getId());
    }

    @Test
    void listarPendientesSinPermiso() {

        responderCon(403, "{\"error\":\"SIN_PERMISO\",\"mensaje\":\"No vinculado\"}");

        var error = assertThrows(SinPermisoException.class,
                () -> servicio.listarPendientes(PACIENTE));

        assertEquals("No vinculado", error.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "no es json",
            "[null]",
            "[{\"id\":7,\"fechaHora\":\"2026-11-20T10:00\",\"estado\":\"PROGRAMADA\"}]"})
    void listarPendientesRespuestaNoValida(String respuesta) {

        responderCon(200, respuesta);

        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.listarPendientes(PACIENTE));
    }

    @Test
    void listarPendientesErrorServidor() {

        responderCon(500, "");

        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.listarPendientes(PACIENTE));
    }

    @Test
    void responderEnviaSoloLosDatosDelPaciente() throws Exception {

        responderCon(201, ENCUESTA);

        var encuesta = servicio.responder(PACIENTE,
                new DatosEncuesta(7L, 4, "  Bien  "));

        assertEquals("POST", metodoRecibido);
        assertEquals("/encuestas", rutaRecibida);

        var json = JsonParser.parseString(cuerpoRecibido).getAsJsonObject();

        assertEquals(7L, json.get("citaId").getAsLong());
        assertEquals(4, json.get("puntuacion").getAsInt());
        assertEquals("Bien", json.get("comentario").getAsString());
        assertFalse(json.has("id"));
        assertFalse(json.has("pacienteId"));
        assertFalse(json.has("fechaHora"));

        assertEquals(1L, encuesta.id());
        assertEquals(7L, encuesta.citaId());
    }

    @Test
    void responderSinComentarioNoLoEnvia() throws Exception {

        responderCon(201, ENCUESTA);

        servicio.responder(PACIENTE, new DatosEncuesta(7L, 4, "   "));

        var json = JsonParser.parseString(cuerpoRecibido).getAsJsonObject();

        assertTrue(!json.has("comentario") || json.get("comentario").isJsonNull());
    }

    @Test
    void erroresDelServidorSeTraducen() {

        responderCon(400, "{\"mensaje\":\"Datos malos\"}");
        assertEquals("Datos malos", assertThrows(
                IllegalArgumentException.class, this::responderValida).getMessage());

        responderCon(403, "{\"mensaje\":\"Sin permiso\"}");
        assertThrows(SinPermisoException.class, this::responderValida);

        responderCon(404, "{\"mensaje\":\"No existe\"}");
        assertThrows(CitaNoEncontradaException.class, this::responderValida);

        responderCon(409, "{\"mensaje\":\"La prueba ya tiene una encuesta\"}");
        assertEquals("La prueba ya tiene una encuesta", assertThrows(
                CitaNoValorableException.class, this::responderValida).getMessage());

        responderCon(409, "sin json");
        assertEquals("No se pudo procesar la encuesta", assertThrows(
                CitaNoValorableException.class, this::responderValida).getMessage());

        responderCon(500, "");
        assertThrows(ServicioNoDisponibleException.class, this::responderValida);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "no es json",
            "{\"id\":null,\"citaId\":7,\"fechaHora\":\"2026-12-04T12:00\"}",
            "{\"id\":1,\"citaId\":8,\"fechaHora\":\"2026-12-04T12:00\"}",
            "{\"id\":1,\"citaId\":7}"})
    void responderRespuestaNoValida(String respuesta) {

        responderCon(201, respuesta);

        assertThrows(ServicioNoDisponibleException.class, this::responderValida);
    }

    private void responderValida() throws Exception {
        servicio.responder(PACIENTE, new DatosEncuesta(7L, 4, null));
    }

    @Test
    void validacionEnElClienteSinLlamarAlServidor() {

        assertThrows(IllegalArgumentException.class,
                () -> servicio.responder(PACIENTE, null));
        assertThrows(IllegalArgumentException.class,
                () -> servicio.responder(PACIENTE, new DatosEncuesta(null, 3, null)));
        assertThrows(IllegalArgumentException.class,
                () -> servicio.responder(PACIENTE, new DatosEncuesta(0L, 3, null)));
        assertThrows(IllegalArgumentException.class,
                () -> servicio.responder(PACIENTE, new DatosEncuesta(7L, null, null)));
        assertThrows(IllegalArgumentException.class,
                () -> servicio.responder(PACIENTE, new DatosEncuesta(7L, 0, null)));
        assertThrows(IllegalArgumentException.class,
                () -> servicio.responder(PACIENTE, new DatosEncuesta(7L, 6, null)));
        assertThrows(IllegalArgumentException.class,
                () -> servicio.responder(PACIENTE,
                        new DatosEncuesta(7L, 3, "x".repeat(501))));

        assertNull(metodoRecibido);
    }

    @Test
    void comentarioDeQuinientosCaracteresEsValido() {

        assertEquals(500, EncuestasServiceHttp.validar(
                new DatosEncuesta(7L, 1, "x".repeat(500))).length());
    }

    @Test
    void soloPacientes() {

        for (Usuario usuario : new Usuario[] {
                null,
                new Usuario(" ", Rol.PACIENTE),
                new Usuario("medico1", Rol.MEDICO)}) {

            assertThrows(SinPermisoException.class,
                    () -> servicio.listarPendientes(usuario));
            assertThrows(SinPermisoException.class,
                    () -> servicio.responder(usuario,
                            new DatosEncuesta(7L, 4, null)));
        }

        assertNull(metodoRecibido);
    }

    @Test
    void servidorCaido() {

        servidor.stop(0);

        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.listarPendientes(PACIENTE));
    }

    @Test
    void direccionObligatoria() {

        assertThrows(IllegalArgumentException.class,
                () -> new EncuestasServiceHttp(" "));
        assertThrows(IllegalArgumentException.class,
                () -> new EncuestasServiceHttp(null));
    }
}
