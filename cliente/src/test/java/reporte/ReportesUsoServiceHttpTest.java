package reporte;

import static org.junit.jupiter.api.Assertions.*;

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

class ReportesUsoServiceHttpTest {

    private HttpServer servidor;

    private ReportesUsoServiceHttp servicio;

    private final Usuario admin =
            new Usuario("admin", Rol.ADMINISTRADOR);

    private final LocalDate desde =
            LocalDate.of(2026, 12, 1);

    private final LocalDate hasta =
            LocalDate.of(2026, 12, 3);

    private volatile int codigo;
    private volatile String cuerpo;

    private volatile String metodoRecibido;
    private volatile String rutaRecibida;
    private volatile String consultaRecibida;
    private volatile String usuarioRecibido;
    private volatile String rolRecibido;

    private static final String REPORTE_JSON = """
            {
                "desde": "2026-12-01",
                "hasta": "2026-12-03",
                "solicitudes": 5,
                "anulaciones": 1,
                "informes": 3,
                "detalle": [
                    {
                        "fecha": "2026-12-02",
                        "solicitudes": 5,
                        "anulaciones": 1,
                        "informes": 3
                    }
                ]
            }
            """;

    @BeforeEach
    void preparar() throws Exception {

        codigo = 200;
        cuerpo = REPORTE_JSON;

        servidor = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0);

        servidor.createContext(
                "/reportes/uso", exchange -> {

            metodoRecibido = exchange.getRequestMethod();

            rutaRecibida = exchange.getRequestURI()
                    .getPath();

            consultaRecibida = exchange.getRequestURI()
                    .getQuery();

            usuarioRecibido = exchange.getRequestHeaders()
                    .getFirst("X-Usuario");

            rolRecibido = exchange.getRequestHeaders()
                    .getFirst("X-Rol");

            byte[] respuesta = cuerpo.getBytes(
                    StandardCharsets.UTF_8);

            exchange.getResponseHeaders().set(
                    "Content-Type", "application/json");

            exchange.sendResponseHeaders(
                    codigo, respuesta.length);

            try (var salida = exchange.getResponseBody()) {

                salida.write(respuesta);
            }

            exchange.close();
        });

        servidor.start();

        servicio = new ReportesUsoServiceHttp(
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
    void generaReporteYEnviaPeticionCorrecta()
            throws Exception {

        ReporteUso reporte = servicio.generar(
                admin, desde, hasta);

        assertEquals(5, reporte.solicitudes());
        assertEquals(1, reporte.anulaciones());
        assertEquals(3, reporte.informes());

        assertEquals(1, reporte.detalle().size());

        assertEquals("GET", metodoRecibido);
        assertEquals("/reportes/uso", rutaRecibida);

        assertEquals(
                "desde=2026-12-01&hasta=2026-12-03",
                consultaRecibida);

        assertEquals("admin", usuarioRecibido);
        assertEquals("ADMINISTRADOR", rolRecibido);
    }

    @Test
    void aceptaReporteSinActividad()
            throws Exception {

        cuerpo = """
                {
                    "desde": "2026-12-01",
                    "hasta": "2026-12-03",
                    "solicitudes": 0,
                    "anulaciones": 0,
                    "informes": 0,
                    "detalle": []
                }
                """;

        ReporteUso reporte = servicio.generar(
                admin, desde, hasta);

        assertEquals(0, reporte.solicitudes());
        assertTrue(reporte.detalle().isEmpty());
    }

    @Test
    void gestionaError400() {

        codigo = 400;
        cuerpo = "{\"mensaje\":\"Fechas incorrectas\"}";

        var error = assertThrows(
                IllegalArgumentException.class,
                () -> servicio.generar(admin, desde, hasta));

        assertEquals("Fechas incorrectas",
                error.getMessage());
    }

    @Test
    void gestionaError403() {

        codigo = 403;
        cuerpo = "{\"mensaje\":\"Sin permiso\"}";

        assertThrows(SinPermisoException.class,
                () -> servicio.generar(admin, desde, hasta));
    }

    @Test
    void gestionaError500() {

        codigo = 500;
        cuerpo = "Error del servidor";

        var error = assertThrows(
                ServicioNoDisponibleException.class,
                () -> servicio.generar(admin, desde, hasta));

        assertEquals("Error HTTP 500",
                error.getMessage());
    }

    @Test
    void rechazaJsonIncorrecto() {

        cuerpo = "{";

        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.generar(admin, desde, hasta));
    }

    @Test
    void rechazaReporteNulo() {

        cuerpo = "null";

        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.generar(admin, desde, hasta));
    }

    @Test
    void rechazaReporteIncompleto() {

        cuerpo = "{}";

        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.generar(admin, desde, hasta));
    }

    @Test
    void rechazaPeriodoDiferente() {

        cuerpo = REPORTE_JSON.replace(
                "2026-12-01", "2026-11-01");

        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.generar(admin, desde, hasta));

        cuerpo = REPORTE_JSON.replace(
                "2026-12-03", "2026-12-04");

        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.generar(admin, desde, hasta));
    }

    @Test
    void rechazaDetalleFueraDelPeriodo() {

        cuerpo = REPORTE_JSON.replace(
                "2026-12-02", "2026-11-30");

        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.generar(admin, desde, hasta));

        cuerpo = REPORTE_JSON.replace(
                "2026-12-02", "2026-12-10");

        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.generar(admin, desde, hasta));
    }

    @Test
    void rechazaCantidadesNegativas() {

        cuerpo = REPORTE_JSON.replace(
                "\"solicitudes\": 5",
                "\"solicitudes\": -5");

        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.generar(admin, desde, hasta));

        cuerpo = REPORTE_JSON.replace(
                "\"anulaciones\": 1",
                "\"anulaciones\": -1");

        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.generar(admin, desde, hasta));

        cuerpo = REPORTE_JSON.replace(
                "\"informes\": 3",
                "\"informes\": -3");

        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.generar(admin, desde, hasta));
    }

    @Test
    void rechazaTotalesIncoherentes() {

        cuerpo = REPORTE_JSON.replaceFirst(
                "\"solicitudes\": 5",
                "\"solicitudes\": 9");

        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.generar(admin, desde, hasta));

        cuerpo = REPORTE_JSON.replaceFirst(
                "\"anulaciones\": 1",
                "\"anulaciones\": 9");

        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.generar(admin, desde, hasta));

        cuerpo = REPORTE_JSON.replaceFirst(
                "\"informes\": 3",
                "\"informes\": 9");

        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.generar(admin, desde, hasta));
    }

    @Test
    void rechazaUsuariosSinPermiso() {

        Usuario medico = new Usuario(
                "medico", Rol.MEDICO);

        assertThrows(SinPermisoException.class,
                () -> servicio.generar(medico, desde, hasta));

        assertThrows(SinPermisoException.class,
                () -> servicio.generar(null, desde, hasta));
    }

    @Test
    void rechazaIntervalosInvalidos() {

        assertThrows(IllegalArgumentException.class,
                () -> servicio.generar(admin, hasta, desde));
    }

    @Test
    void gestionaServidorNoDisponible() {

        servidor.stop(0);
        servidor = null;

        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.generar(admin, desde, hasta));
    }

    @Test
    void rechazaDireccionVacia() {

        assertThrows(IllegalArgumentException.class,
                () -> new ReportesUsoServiceHttp(" "));

        assertThrows(IllegalArgumentException.class,
                () -> new ReportesUsoServiceHttp(null));
    }
}