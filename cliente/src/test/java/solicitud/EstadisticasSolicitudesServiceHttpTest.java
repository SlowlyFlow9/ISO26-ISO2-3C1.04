package solicitud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.net.InetSocketAddress;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;

import paciente.Rol;
import paciente.ServicioNoDisponibleException;
import paciente.SinPermisoException;
import paciente.Usuario;

class EstadisticasSolicitudesServiceHttpTest {

    private static final String RESPUESTA = """
            {
                "totalSolicitudes": 3,
                "porEstado": [
                    {"estado": "PENDIENTE_CITACION", "cantidad": 2},
                    {"estado": "ANULADA", "cantidad": 1}
                ],
                "porTipoPrueba": [
                    {"tipoPruebaId": 5, "cantidad": 3}
                ],
                "porPrioridad": [
                    {"prioridad": "URGENTE", "cantidad": 2},
                    {"prioridad": "ORDINARIA", "cantidad": 1}
                ]
            }
            """;

    private HttpServer servidor;
    private EstadisticasSolicitudesServiceHttp servicio;
    private final Usuario medico =
            new Usuario("medico", Rol.MEDICO, 7L);
    private final AtomicInteger peticiones = new AtomicInteger();

    private volatile int codigo;
    private volatile String cuerpo;
    private volatile String metodoRecibido;
    private volatile String rutaRecibida;
    private volatile String consultaRecibida;
    private volatile String usuarioRecibido;
    private volatile String rolRecibido;
    private volatile String medicoIdRecibido;

    @BeforeEach
    void preparar() throws Exception {
        codigo = 200;
        cuerpo = RESPUESTA;
        peticiones.set(0);

        servidor = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/estadisticas/solicitudes", exchange -> {
            peticiones.incrementAndGet();
            metodoRecibido = exchange.getRequestMethod();
            rutaRecibida = exchange.getRequestURI().getPath();
            consultaRecibida = exchange.getRequestURI().getQuery();
            usuarioRecibido = exchange.getRequestHeaders().getFirst("X-Usuario");
            rolRecibido = exchange.getRequestHeaders().getFirst("X-Rol");
            medicoIdRecibido = exchange.getRequestHeaders()
                    .getFirst("X-Medico-Id");

            byte[] respuesta = cuerpo.getBytes(
                    java.nio.charset.StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set(
                    "Content-Type", "application/json");
            exchange.sendResponseHeaders(codigo, respuesta.length);
            try (var salida = exchange.getResponseBody()) {
                salida.write(respuesta);
            }
        });
        servidor.start();

        servicio = new EstadisticasSolicitudesServiceHttp(
                "http://127.0.0.1:"
                        + servidor.getAddress().getPort() + "/");
    }

    @AfterEach
    void cerrar() {
        if (servidor != null) {
            servidor.stop(0);
        }
    }

    @Test
    void consultaPeriodoYEnvíaLaIdentidadDelMedico() throws Exception {
        EstadisticasSolicitudes resultado = servicio.consultar(
                medico,
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 3));

        assertEquals(3, resultado.totalSolicitudes());
        assertEquals(2, resultado.porEstado().size());
        assertEquals(5, resultado.porTipoPrueba().get(0).tipoPruebaId());
        assertEquals(2, resultado.porPrioridad().size());
        assertEquals("GET", metodoRecibido);
        assertEquals("/estadisticas/solicitudes", rutaRecibida);
        assertEquals("desde=2026-12-01&hasta=2026-12-03",
                consultaRecibida);
        assertEquals("medico", usuarioRecibido);
        assertEquals("MEDICO", rolRecibido);
        assertEquals("7", medicoIdRecibido);
    }

    @Test
    void consultaSinPeriodoNoAñadeParametros() throws Exception {
        servicio.consultar(medico, null, null);

        assertEquals(null, consultaRecibida);
    }

    @Test
    void rechazaUsuariosSinPermisoAntesDeEnviarLaPeticion() {
        assertThrows(SinPermisoException.class,
                () -> servicio.consultar(
                        new Usuario("admin", Rol.ADMINISTRADOR, 7L),
                        null, null));
        assertThrows(SinPermisoException.class,
                () -> servicio.consultar(
                        new Usuario("medico", Rol.MEDICO),
                        null, null));
        assertEquals(0, peticiones.get());
    }

    @Test
    void gestionaErroresHttp() {
        codigo = 400;
        cuerpo = "{\"mensaje\":\"Fechas incorrectas\"}";
        assertEquals("Fechas incorrectas",
                assertThrows(IllegalArgumentException.class,
                        () -> servicio.consultar(medico, null, null))
                        .getMessage());

        codigo = 403;
        cuerpo = "{\"mensaje\":\"Sin permiso\"}";
        assertEquals("Sin permiso",
                assertThrows(SinPermisoException.class,
                        () -> servicio.consultar(medico, null, null))
                        .getMessage());

        codigo = 404;
        cuerpo = "No encontrado";
        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.consultar(medico, null, null));
    }

    @Test
    void rechazaRespuestasJsonIncorrectasOIncoherentes() {
        cuerpo = "{";
        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.consultar(medico, null, null));

        cuerpo = RESPUESTA.replace(
                "\"totalSolicitudes\": 3", "\"totalSolicitudes\": 4");
        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.consultar(medico, null, null));

        cuerpo = RESPUESTA.replace(
                "\"cantidad\": 2", "\"cantidad\": -2");
        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.consultar(medico, null, null));
    }

    @Test
    void rechazaIntervaloInvalidoAntesDeEnviarLaPeticion() {
        assertThrows(IllegalArgumentException.class,
                () -> servicio.consultar(
                        medico,
                        LocalDate.of(2026, 12, 3),
                        LocalDate.of(2026, 12, 1)));
        assertEquals(0, peticiones.get());
    }

    @Test
    void rechazaDireccionVacia() {
        assertThrows(IllegalArgumentException.class,
                () -> new EstadisticasSolicitudesServiceHttp(" "));
        assertThrows(IllegalArgumentException.class,
                () -> new EstadisticasSolicitudesServiceHttp(null));
    }
}
