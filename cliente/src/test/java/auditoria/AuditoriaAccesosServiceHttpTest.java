package auditoria;

import static org.junit.jupiter.api.Assertions.*;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;

import paciente.Rol;
import paciente.ServicioNoDisponibleException;
import paciente.SinPermisoException;
import paciente.Usuario;

class AuditoriaAccesosServiceHttpTest {

    private static final String ACCESOS_JSON = """
            [
                {
                    "id": 1,
                    "usuario": "medico",
                    "rol": "MEDICO",
                    "fechaHora": "2026-12-01T10:15:30",
                    "operacion": "GET",
                    "recurso": "/pacientes",
                    "recursoId": 12,
                    "resultado": "PERMITIDO"
                }
            ]
            """;

    private HttpServer servidor;
    private AuditoriaAccesosServiceHttp servicio;
    private final Usuario admin =
            new Usuario("admin", Rol.ADMINISTRADOR);

    private volatile int codigo;
    private volatile String cuerpo;
    private volatile String metodoRecibido;
    private volatile String rutaRecibida;
    private volatile String usuarioRecibido;
    private volatile String rolRecibido;

    @BeforeEach
    void preparar() throws Exception {
        codigo = 200;
        cuerpo = ACCESOS_JSON;
        servidor = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext(
                "/auditoria/accesos", exchange -> {
                    metodoRecibido = exchange.getRequestMethod();
                    rutaRecibida = exchange.getRequestURI().getPath();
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
                });
        servidor.start();
        servicio = new AuditoriaAccesosServiceHttp(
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
    void consultaAccesosYEnviaIdentidadDelAdministrador() throws Exception {
        var accesos = servicio.listarAccesos(admin);

        assertEquals(1, accesos.size());
        assertEquals(1, accesos.get(0).id());
        assertEquals("medico", accesos.get(0).usuario());
        assertEquals("2026-12-01T10:15:30",
                accesos.get(0).fechaHora().toString());
        assertEquals(ResultadoAcceso.PERMITIDO,
                accesos.get(0).resultado());
        assertEquals("GET", metodoRecibido);
        assertEquals("/auditoria/accesos", rutaRecibida);
        assertEquals("admin", usuarioRecibido);
        assertEquals("ADMINISTRADOR", rolRecibido);
    }

    @Test
    void aceptaListaVacia() throws Exception {
        cuerpo = "[]";
        assertTrue(servicio.listarAccesos(admin).isEmpty());
    }

    @Test
    void rechazaSolicitanteSinRolAdministrador() {
        assertThrows(SinPermisoException.class,
                () -> servicio.listarAccesos(
                        new Usuario("medico", Rol.MEDICO)));
        assertThrows(SinPermisoException.class,
                () -> servicio.listarAccesos(null));
    }

    @Test
    void gestionaRespuesta403() {
        codigo = 403;
        cuerpo = "{\"error\":\"SIN_PERMISO\"}";
        assertThrows(SinPermisoException.class,
                () -> servicio.listarAccesos(admin));
    }

    @Test
    void gestionaErrorDelServidor() {
        codigo = 500;
        assertEquals("Error HTTP 500",
                assertThrows(ServicioNoDisponibleException.class,
                        () -> servicio.listarAccesos(admin))
                        .getMessage());
    }

    @Test
    void rechazaJsonIncorrectoORegistroIncompleto() {
        cuerpo = "{";
        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.listarAccesos(admin));

        cuerpo = "[{}]";
        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.listarAccesos(admin));
    }

    @Test
    void detectaServidorNoDisponible() {
        servidor.stop(0);
        servidor = null;
        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.listarAccesos(admin));
    }

    @Test
    void rechazaDireccionVacia() {
        assertThrows(IllegalArgumentException.class,
                () -> new AuditoriaAccesosServiceHttp(" "));
        assertThrows(IllegalArgumentException.class,
                () -> new AuditoriaAccesosServiceHttp(null));
    }
}
