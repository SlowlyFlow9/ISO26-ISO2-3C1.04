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
import solicitud.Prioridad;

class TiemposEsperaServiceHttpTest {

    private static final String RUTA =
            "/reportes/tiempos-espera";
    private static final String JSON = """
            {
              "desde":"2026-12-01",
              "hasta":"2026-12-03",
              "grupos":[{
                "tipoPruebaId":7,
                "prioridad":"URGENTE",
                "solicitudesConCita":2,
                "mediaDiasConCita":1.25,
                "solicitudesPendientes":1,
                "mediaDiasPendientes":0.5
              }]
            }
            """;

    private HttpServer servidor;
    private TiemposEsperaServiceHttp servicio;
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
        servicio = new TiemposEsperaServiceHttp(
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
    void enviaPeriodoFiltrosEIdentidadYLeeGrupos()
            throws Exception {
        var informe = servicio.consultar(
                admin, desde, hasta, 7L, Prioridad.URGENTE);

        assertEquals(1, informe.grupos().size());
        assertEquals(1.25,
                informe.grupos().get(0).mediaDiasConCita());
        assertEquals(RUTA, rutaRecibida);
        assertEquals(
                "desde=2026-12-01&hasta=2026-12-03"
                        + "&tipoPruebaId=7&prioridad=URGENTE",
                consultaRecibida);
        assertEquals("admin", usuarioRecibido);
        assertEquals("PERSONAL_ADMINISTRATIVO", rolRecibido);
    }

    @Test
    void aceptaMediaOmitidaCuandoNoHaySolicitudesDeEseTipo()
            throws Exception {
        cuerpo = """
                {
                  "desde":"2026-12-01",
                  "hasta":"2026-12-03",
                  "grupos":[{
                    "tipoPruebaId":7,
                    "prioridad":"URGENTE",
                    "solicitudesConCita":0,
                    "solicitudesPendientes":1,
                    "mediaDiasPendientes":0.5
                  }]
                }
                """;

        var informe = servicio.consultar(
                admin, desde, hasta, null, null);

        assertEquals(0, informe.grupos().get(0).solicitudesConCita());
        assertNull(informe.grupos().get(0).mediaDiasConCita());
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
    void rechazaJsonYGruposInvalidos() {
        cuerpo = "{";
        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.consultar(
                        admin, desde, hasta, null, null));

        cuerpo = JSON.replace("\"tipoPruebaId\":7",
                "\"tipoPruebaId\":0");
        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.consultar(
                        admin, desde, hasta, null, null));

        cuerpo = JSON.replace("\"mediaDiasConCita\":1.25",
                "\"mediaDiasConCita\":-1");
        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.consultar(
                        admin, desde, hasta, null, null));

        cuerpo = JSON.replace("\"solicitudesConCita\":2",
                "\"solicitudesConCita\":0");
        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.consultar(
                        admin, desde, hasta, null, null));
    }

    @Test
    void rechazaPeriodoFiltrosYPermisoAntesDeLlamarAlServidor() {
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
