package reporte;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;

import paciente.Rol;
import paciente.ServicioNoDisponibleException;
import paciente.SinPermisoException;
import paciente.Usuario;

class OcupacionAgendasServiceHttpTest {

    private static final String RUTA =
            "/reportes/ocupacion-agendas";
    private static final String JSON = """
            {
              "desde":"2026-12-01",
              "hasta":"2026-12-03",
              "agendas":[{
                "agendaId":4,
                "medicoId":12,
                "fecha":"2026-12-02",
                "huecosOcupados":1,
                "capacidad":2,
                "porcentajeOcupacion":50.0
              }]
            }
            """;

    private HttpServer servidor;
    private OcupacionAgendasServiceHttp servicio;
    private final Usuario admin =
            new Usuario("admin", Rol.PERSONAL_ADMINISTRATIVO);
    private final LocalDate desde =
            LocalDate.of(2026, 12, 1);
    private final LocalDate hasta =
            LocalDate.of(2026, 12, 3);

    private volatile int codigo;
    private volatile String cuerpo;
    private volatile String rutaRecibida;
    private volatile String consultaRecibida;
    private volatile String usuarioRecibido;
    private volatile String rolRecibido;

    @BeforeEach
    void preparar() throws Exception {
        codigo = 200;
        cuerpo = JSON;
        servidor = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext(RUTA, exchange -> {
            rutaRecibida = exchange.getRequestURI().getPath();
            consultaRecibida = exchange.getRequestURI().getQuery();
            usuarioRecibido = exchange.getRequestHeaders()
                    .getFirst("X-Usuario");
            rolRecibido = exchange.getRequestHeaders()
                    .getFirst("X-Rol");
            byte[] respuesta = cuerpo.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set(
                    "Content-Type", "application/json");
            exchange.sendResponseHeaders(codigo, respuesta.length);
            try (var salida = exchange.getResponseBody()) {
                salida.write(respuesta);
            }
        });
        servidor.start();
        servicio = new OcupacionAgendasServiceHttp(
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
    void enviaPeriodoFiltrosEIdentidadCorrectamente()
            throws Exception {
        var informe = servicio.consultar(
                admin, desde, hasta, 12L, 4L);

        assertEquals(1, informe.agendas().size());
        assertEquals(50.0,
                informe.agendas().get(0).porcentajeOcupacion());
        assertEquals(RUTA, rutaRecibida);
        assertEquals(
                "desde=2026-12-01&hasta=2026-12-03"
                        + "&medicoId=12&agendaId=4",
                consultaRecibida);
        assertEquals("admin", usuarioRecibido);
        assertEquals("PERSONAL_ADMINISTRATIVO", rolRecibido);
    }

    @Test
    void aceptaAgendaSinPorcentaje()
            throws Exception {
        cuerpo = """
                {
                  "desde":"2026-12-01",
                  "hasta":"2026-12-03",
                  "agendas":[{
                    "agendaId":4,
                    "medicoId":12,
                    "fecha":"2026-12-02",
                    "huecosOcupados":0,
                    "capacidad":0
                  }]
                }
                """;

        var informe = servicio.consultar(
                admin, desde, hasta, null, null);

        assertEquals(0, informe.agendas().get(0).capacidad());
        assertNull(
                informe.agendas().get(0).porcentajeOcupacion());
    }

    @Test
    void convierteErroresHttp() {
        cuerpo = "{\"mensaje\":\"Fechas incorrectas\"}";
        codigo = 400;
        assertThrows(IllegalArgumentException.class,
                () -> servicio.consultar(
                        admin, desde, hasta, null, null));

        codigo = 403;
        assertThrows(SinPermisoException.class,
                () -> servicio.consultar(
                        admin, desde, hasta, null, null));

        codigo = 500;
        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.consultar(
                        admin, desde, hasta, null, null));
    }

    @Test
    void rechazaRespuestaInvalida() {
        cuerpo = "{";
        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.consultar(
                        admin, desde, hasta, null, null));

        cuerpo = JSON.replace("\"capacidad\":2", "\"capacidad\":0");
        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.consultar(
                        admin, desde, hasta, null, null));

        cuerpo = JSON.replace(
                "\"porcentajeOcupacion\":50.0",
                "\"porcentajeOcupacion\":30.0");
        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.consultar(
                        admin, desde, hasta, null, null));
    }

    @Test
    void rechazaPeriodoYFiltrosInvalidosAntesDeLlamarAlServidor() {
        assertThrows(IllegalArgumentException.class,
                () -> servicio.consultar(
                        admin, hasta, desde, null, null));
        assertThrows(IllegalArgumentException.class,
                () -> servicio.consultar(
                        admin, desde, hasta, 0L, null));
        assertThrows(SinPermisoException.class,
                () -> servicio.consultar(
                        new Usuario("medico", Rol.MEDICO),
                        desde, hasta, null, null));
        assertTrue(rutaRecibida == null);
    }
}
