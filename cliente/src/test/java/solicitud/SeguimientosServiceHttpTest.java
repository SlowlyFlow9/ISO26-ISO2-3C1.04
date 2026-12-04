package solicitud;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import paciente.Rol;
import paciente.ServicioNoDisponibleException;
import paciente.SinPermisoException;
import paciente.Usuario;

/**
 * CU09 - Pruebas HTTP del cliente de seguimientos.
 */
class SeguimientosServiceHttpTest {

    private static final Usuario PACIENTE = new Usuario("paciente1", Rol.PACIENTE);

    private static final String SEGUIMIENTOS =
            "[{\"id\":5,\"pacienteId\":10,\"medicoId\":20,\"tipoPruebaId\":30,"
            + "\"indicacionClinica\":\"Control\",\"justificacion\":\"Revision\","
            + "\"prioridad\":\"ORDINARIA\",\"fechaSolicitud\":\"2026-11-01T09:00\","
            + "\"estado\":\"CITADA\",\"intervalo\":3,\"unidad\":\"MESES\","
            + "\"numeroRepeticiones\":4}]";

    private HttpServer servidor;
    private SeguimientosServiceHttp servicio;

    private volatile int codigo;
    private volatile String cuerpo;
    private volatile String metodoRecibido;
    private volatile String rutaRecibida;
    private volatile String usuarioRecibido;
    private volatile String rolRecibido;

    @BeforeEach
    void preparar() throws Exception {

        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/seguimientos", this::atender);
        servidor.start();

        servicio = new SeguimientosServiceHttp(
                " http://127.0.0.1:" + servidor.getAddress().getPort() + "/ ");
    }

    private void atender(HttpExchange peticion) throws IOException {

        metodoRecibido = peticion.getRequestMethod();
        rutaRecibida = peticion.getRequestURI().getPath();
        usuarioRecibido = peticion.getRequestHeaders().getFirst("X-Usuario");
        rolRecibido = peticion.getRequestHeaders().getFirst("X-Rol");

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
    void listarSeguimientos() throws Exception {

        responderCon(200, SEGUIMIENTOS);

        var seguimientos = servicio.listarMisSeguimientos(PACIENTE);

        assertEquals("GET", metodoRecibido);
        assertEquals("/seguimientos", rutaRecibida);
        assertEquals("paciente1", usuarioRecibido);
        assertEquals("PACIENTE", rolRecibido);

        assertEquals(1, seguimientos.size());
        var s = seguimientos.get(0);
        assertEquals(5L, s.getId());
        assertEquals(3, s.getIntervalo());
        assertEquals(UnidadPeriodicidad.MESES, s.getUnidad());
        assertEquals(4, s.getNumeroRepeticiones());
        assertEquals(EstadoSolicitud.CITADA, s.getEstado());
        assertEquals(LocalDateTime.of(2026, 11, 1, 9, 0), s.getFechaSolicitud());
    }

    @Test
    void listaVacia() throws Exception {

        responderCon(200, "[]");

        assertTrue(servicio.listarMisSeguimientos(PACIENTE).isEmpty());
    }

    @Test
    void sinPermisoDelServidor() {

        responderCon(403, "{\"error\":\"SIN_PERMISO\",\"mensaje\":\"No vinculado\"}");
        assertEquals("No vinculado", assertThrows(SinPermisoException.class,
                () -> servicio.listarMisSeguimientos(PACIENTE)).getMessage());

        responderCon(403, "sin json");
        assertEquals("No tienes permiso para ver las pruebas de seguimiento",
                assertThrows(SinPermisoException.class,
                        () -> servicio.listarMisSeguimientos(PACIENTE)).getMessage());
    }

    @Test
    void errorDelServidor() {

        responderCon(500, "");

        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.listarMisSeguimientos(PACIENTE));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "no es json",
            "null",
            "[null]",
            "[{\"id\":5,\"estado\":\"CITADA\"}]",
            "[{\"id\":5,\"estado\":\"CITADA\",\"intervalo\":3,\"numeroRepeticiones\":4}]",
            "[{\"id\":5,\"estado\":\"CITADA\",\"intervalo\":3,\"unidad\":\"MESES\"}]",
            "[{\"id\":5,\"intervalo\":3,\"unidad\":\"MESES\",\"numeroRepeticiones\":4}]"})
    void respuestaNoValida(String respuesta) {

        responderCon(200, respuesta);

        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.listarMisSeguimientos(PACIENTE));
    }

    @Test
    void soloPacientesSinLlamarAlServidor() {

        for (Usuario usuario : new Usuario[] {
                null,
                new Usuario(" ", Rol.PACIENTE),
                new Usuario("medico1", Rol.MEDICO)}) {

            assertThrows(SinPermisoException.class,
                    () -> servicio.listarMisSeguimientos(usuario));
        }

        assertNull(metodoRecibido);
    }

    @Test
    void servidorCaido() {

        servidor.stop(0);

        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.listarMisSeguimientos(PACIENTE));
    }

    @Test
    void direccionObligatoria() {

        assertThrows(IllegalArgumentException.class,
                () -> new SeguimientosServiceHttp(" "));
        assertThrows(IllegalArgumentException.class,
                () -> new SeguimientosServiceHttp(null));
    }
}
