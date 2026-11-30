package incidencia;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import cita.CitaNoEncontradaException;
import paciente.Rol;
import paciente.ServicioNoDisponibleException;
import paciente.SinPermisoException;
import paciente.Usuario;

/**
 * CU07 - Pruebas HTTP del cliente.
 */
class IncidenciasPacienteServiceHttpTest {

    private static final Usuario PACIENTE =
            new Usuario("paciente1", Rol.PACIENTE);

    private static final String RESPUESTA =
            "{\"id\":1,\"pacienteId\":10,"
            + "\"descripcion\":\"Problema con mi cita\","
            + "\"fechaHora\":\"2026-11-29T16:00\"}";

    private HttpServer servidor;
    private IncidenciasPacienteServiceHttp servicio;

    private volatile int codigo;
    private volatile String cuerpo;
    private volatile String cuerpoRecibido;
    private volatile String metodoRecibido;
    private volatile String rutaRecibida;
    private volatile String usuarioRecibido;
    private volatile String rolRecibido;

    @BeforeEach
    void preparar() throws Exception {

        codigo = 201;
        cuerpo = RESPUESTA;

        servidor = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0);

        servidor.createContext(
                "/incidencias-pacientes", this::atender);

        servidor.start();

        servicio = new IncidenciasPacienteServiceHttp(
                "http://127.0.0.1:"
                + servidor.getAddress().getPort());
    }

    private void atender(HttpExchange peticion)
            throws IOException {

        metodoRecibido = peticion.getRequestMethod();
        rutaRecibida = peticion.getRequestURI().getPath();

        usuarioRecibido = peticion.getRequestHeaders()
                .getFirst("X-Usuario");

        rolRecibido = peticion.getRequestHeaders()
                .getFirst("X-Rol");

        cuerpoRecibido = new String(
                peticion.getRequestBody().readAllBytes(),
                StandardCharsets.UTF_8);

        byte[] datos = cuerpo.getBytes(
                StandardCharsets.UTF_8);

        peticion.getResponseHeaders().set(
                "Content-Type", "application/json");

        peticion.sendResponseHeaders(codigo, datos.length);

        try (var salida = peticion.getResponseBody()) {
            salida.write(datos);
        }
    }

    @AfterEach
    void cerrar() {

        if (servidor != null) {
            servidor.stop(0);
        }
    }

    @Test
    void registrarIncidenciaSinCita() throws Exception {

        var incidencia = servicio.comunicarIncidencia(
                PACIENTE,
                new DatosIncidenciaPaciente(
                        "Problema con mi cita", null));

        assertEquals("POST", metodoRecibido);
        assertEquals("/incidencias-pacientes", rutaRecibida);
        assertEquals("paciente1", usuarioRecibido);
        assertEquals("PACIENTE", rolRecibido);

        var json = JsonParser.parseString(
                cuerpoRecibido).getAsJsonObject();

        assertEquals("Problema con mi cita",
                json.get("descripcion").getAsString());

        assertFalse(json.has("pacienteId"));
        assertFalse(json.has("id"));
        assertFalse(json.has("fechaHora"));

        assertEquals(1L, incidencia.id());
        assertEquals(10L, incidencia.pacienteId());
    }

    @Test
    void registrarIncidenciaConCita() throws Exception {

        var incidencia = servicio.comunicarIncidencia(
                PACIENTE,
                new DatosIncidenciaPaciente(
                        "Problema con mi cita", 5L));

        var json = JsonParser.parseString(
                cuerpoRecibido).getAsJsonObject();

        assertEquals(5L,
                json.get("citaId").getAsLong());

        assertEquals(
                LocalDateTime.of(2026, 11, 29, 16, 0),
                incidencia.fechaHora());
    }

    @Test
    void eliminarEspaciosDescripcion() throws Exception {

        servicio.comunicarIncidencia(
                PACIENTE,
                new DatosIncidenciaPaciente(
                        "  Problema con mi cita  ", null));

        var json = JsonParser.parseString(
                cuerpoRecibido).getAsJsonObject();

        assertEquals("Problema con mi cita",
                json.get("descripcion").getAsString());
    }

    @Test
    void rechazarDescripcionVacia() {

        assertThrows(IllegalArgumentException.class,
                () -> servicio.comunicarIncidencia(
                        PACIENTE,
                        new DatosIncidenciaPaciente(
                                "   ", null)));

        assertThrows(IllegalArgumentException.class,
                () -> servicio.comunicarIncidencia(
                        PACIENTE, null));
    }

    @Test
    void rechazarCitaInvalida() {

        assertThrows(IllegalArgumentException.class,
                () -> servicio.comunicarIncidencia(
                        PACIENTE,
                        new DatosIncidenciaPaciente(
                                "Problema", -1L)));
    }

    @Test
    void rechazarUsuarioNulo() {

        assertThrows(SinPermisoException.class,
                () -> servicio.comunicarIncidencia(
                        null,
                        new DatosIncidenciaPaciente(
                                "Problema", null)));
    }

    @Test
    void rechazarRolIncorrecto() {

        Usuario medico =
                new Usuario("medico", Rol.MEDICO);

        assertThrows(SinPermisoException.class,
                () -> servicio.comunicarIncidencia(
                        medico,
                        new DatosIncidenciaPaciente(
                                "Problema", null)));
    }

    @Test
    void gestionarError400() {

        codigo = 400;
        cuerpo = "{\"error\":\"DATOS_INVALIDOS\","
                + "\"mensaje\":\"Descripcion obligatoria\"}";

        var error = assertThrows(
                IllegalArgumentException.class,
                () -> servicio.comunicarIncidencia(
                        PACIENTE,
                        new DatosIncidenciaPaciente(
                                "Problema", null)));

        assertEquals(
                "Descripcion obligatoria",
                error.getMessage());
    }

    @Test
    void gestionarError403() {

        codigo = 403;
        cuerpo = "{\"error\":\"SIN_PERMISO\","
                + "\"mensaje\":\"Sin permiso\"}";

        assertThrows(SinPermisoException.class,
                () -> servicio.comunicarIncidencia(
                        PACIENTE,
                        new DatosIncidenciaPaciente(
                                "Problema", null)));
    }

    @Test
    void gestionarError404() {

        codigo = 404;
        cuerpo = "{\"error\":\"NO_ENCONTRADA\","
                + "\"mensaje\":\"Cita no encontrada\"}";

        assertThrows(CitaNoEncontradaException.class,
                () -> servicio.comunicarIncidencia(
                        PACIENTE,
                        new DatosIncidenciaPaciente(
                                "Problema", 999L)));
    }

    @Test
    void gestionarError500() {

        codigo = 500;
        cuerpo = "{\"error\":\"ERROR_INTERNO\"}";

        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.comunicarIncidencia(
                        PACIENTE,
                        new DatosIncidenciaPaciente(
                                "Problema", null)));
    }

    @Test
    void rechazarRespuestaInvalida() {

        cuerpo = "esto no es JSON";

        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.comunicarIncidencia(
                        PACIENTE,
                        new DatosIncidenciaPaciente(
                                "Problema", null)));

        cuerpo = "{\"id\":1}";

        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.comunicarIncidencia(
                        PACIENTE,
                        new DatosIncidenciaPaciente(
                                "Problema", null)));
    }

    @Test
    void rechazarDireccionInvalida() {

        assertThrows(IllegalArgumentException.class,
                () -> new IncidenciasPacienteServiceHttp(null));

        assertThrows(IllegalArgumentException.class,
                () -> new IncidenciasPacienteServiceHttp("  "));
    }
}
