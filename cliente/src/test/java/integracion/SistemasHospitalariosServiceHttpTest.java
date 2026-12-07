package integracion;

import static org.junit.jupiter.api.Assertions.*;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.NoSuchElementException;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;

import paciente.Rol;
import paciente.ServicioNoDisponibleException;
import paciente.SinPermisoException;
import paciente.Usuario;

class SistemasHospitalariosServiceHttpTest {

    private static final String SISTEMA_JSON = """
            {
                "id": 5,
                "nombre": "Hospital Central",
                "tipo": "RIS",
                "url": "https://ris.example.org",
                "activo": true
            }
            """;

    private HttpServer servidor;
    private SistemasHospitalariosServiceHttp servicio;
    private final Usuario admin =
            new Usuario("admin", Rol.ADMINISTRADOR);

    private volatile int codigo;
    private volatile String cuerpo;
    private volatile String metodoRecibido;
    private volatile String rutaRecibida;
    private volatile String usuarioRecibido;
    private volatile String rolRecibido;
    private volatile String cuerpoRecibido;

    @BeforeEach
    void preparar() throws Exception {
        codigo = 200;
        cuerpo = SISTEMA_JSON;
        servidor = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext(
                "/sistemas-hospitalarios", exchange -> {
                    metodoRecibido = exchange.getRequestMethod();
                    rutaRecibida = exchange.getRequestURI().getPath();
                    usuarioRecibido = exchange.getRequestHeaders()
                            .getFirst("X-Usuario");
                    rolRecibido = exchange.getRequestHeaders()
                            .getFirst("X-Rol");
                    cuerpoRecibido = new String(
                            exchange.getRequestBody().readAllBytes(),
                            StandardCharsets.UTF_8);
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
        servicio = new SistemasHospitalariosServiceHttp(
                "http://127.0.0.1:"
                        + servidor.getAddress().getPort() + "/");
    }

    @AfterEach
    void cerrar() {
        if (servidor != null) {
            servidor.stop(0);
        }
    }

    private DatosSistemaHospitalario datos(boolean activo) {
        return new DatosSistemaHospitalario(
                "Hospital Central", "RIS",
                "https://ris.example.org", activo);
    }

    @Test
    void listaConfiguracionesYEnviaIdentidad() throws Exception {
        cuerpo = "[" + SISTEMA_JSON + "]";

        var sistemas = servicio.listar(admin);

        assertEquals(1, sistemas.size());
        assertEquals(5, sistemas.get(0).id());
        assertEquals("Hospital Central", sistemas.get(0).nombre());
        assertEquals("GET", metodoRecibido);
        assertEquals("/sistemas-hospitalarios", rutaRecibida);
        assertEquals("admin", usuarioRecibido);
        assertEquals("ADMINISTRADOR", rolRecibido);
    }

    @Test
    void aceptaCatalogoVacio() throws Exception {
        cuerpo = "[]";
        assertTrue(servicio.listar(admin).isEmpty());
    }

    @Test
    void creaConfiguracion() throws Exception {
        codigo = 201;

        SistemaHospitalario creado =
                servicio.crear(admin, datos(false));

        assertEquals(5, creado.id());
        assertEquals("POST", metodoRecibido);
        assertEquals("/sistemas-hospitalarios", rutaRecibida);
        assertTrue(cuerpoRecibido.contains("\"nombre\""));
        assertTrue(cuerpoRecibido.contains("\"activo\":false"));
    }

    @Test
    void modificaConfiguracionYEstado() throws Exception {
        cuerpo = SISTEMA_JSON.replace(
                "\"activo\": true", "\"activo\": false");

        SistemaHospitalario modificado =
                servicio.modificar(admin, 5, datos(false));

        assertEquals(5, modificado.id());
        assertFalse(modificado.activo());
        assertEquals("PUT", metodoRecibido);
        assertEquals("/sistemas-hospitalarios/5", rutaRecibida);
    }

    @Test
    void rechazaIdentidadSinAdministrador() {
        assertThrows(SinPermisoException.class,
                () -> servicio.listar(null));
        assertThrows(SinPermisoException.class,
                () -> servicio.listar(
                        new Usuario("medico", Rol.MEDICO)));
        assertThrows(SinPermisoException.class,
                () -> servicio.listar(
                        new Usuario(" ", Rol.ADMINISTRADOR)));
    }

    @Test
    void rechazaDatosInvalidosAntesDeEnviar() {
        assertThrows(IllegalArgumentException.class,
                () -> servicio.crear(admin, null));
        assertThrows(IllegalArgumentException.class,
                () -> servicio.crear(admin,
                        new DatosSistemaHospitalario(
                                "", "RIS",
                                "https://ris.example.org", true)));
        assertNull(metodoRecibido);
    }

    @Test
    void rechazaIdentificadorInvalido() {
        assertThrows(IllegalArgumentException.class,
                () -> servicio.modificar(admin, 0, datos(true)));
        assertNull(metodoRecibido);
    }

    @Test
    void traduceErroresHttp() {
        codigo = 400;
        cuerpo = "{\"mensaje\":\"URL inválida\"}";
        assertEquals("URL inválida",
                assertThrows(IllegalArgumentException.class,
                        () -> servicio.crear(admin, datos(true)))
                        .getMessage());

        codigo = 403;
        assertThrows(SinPermisoException.class,
                () -> servicio.listar(admin));

        codigo = 404;
        assertThrows(NoSuchElementException.class,
                () -> servicio.modificar(admin, 5, datos(true)));

        codigo = 500;
        cuerpo = "Error del servidor";
        assertEquals("Error HTTP 500",
                assertThrows(ServicioNoDisponibleException.class,
                        () -> servicio.listar(admin))
                        .getMessage());
    }

    @Test
    void rechazaRespuestasJsonInvalidas() {
        cuerpo = "{";
        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.listar(admin));

        cuerpo = "[{}]";
        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.listar(admin));

        cuerpo = "null";
        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.modificar(admin, 5, datos(true)));
    }

    @Test
    void informaServidorNoDisponible() {
        servidor.stop(0);
        servidor = null;
        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.listar(admin));
    }

    @Test
    void rechazaDireccionVacia() {
        assertThrows(IllegalArgumentException.class,
                () -> new SistemasHospitalariosServiceHttp(" "));
        assertThrows(IllegalArgumentException.class,
                () -> new SistemasHospitalariosServiceHttp(null));
    }
}
