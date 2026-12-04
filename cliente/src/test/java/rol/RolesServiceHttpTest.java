package rol;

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

class RolesServiceHttpTest {

    private HttpServer servidor;
    private RolesServiceHttp servicio;

    private final Usuario admin =
            new Usuario("admin", Rol.ADMINISTRADOR);

    private volatile int codigo;
    private volatile String cuerpo;

    private volatile String metodoRecibido;
    private volatile String rutaRecibida;
    private volatile String usuarioRecibido;
    private volatile String rolRecibido;
    private volatile String datosRecibidos;

    private static final String ROL_JSON = """
            {
                "id": 5,
                "nombre": "Supervisor",
                "descripcion": "Descripción",
                "activo": true,
                "basico": false,
                "modificadoPor": "admin",
                "fechaModificacion": "2026-12-03T12:00:00"
            }
            """;

    @BeforeEach
    void preparar() throws Exception {

        codigo = 200;
        cuerpo = ROL_JSON;

        servidor = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0);

        servidor.createContext("/roles", exchange -> {

            metodoRecibido = exchange.getRequestMethod();
            rutaRecibida = exchange.getRequestURI().getPath();

            usuarioRecibido = exchange.getRequestHeaders()
                    .getFirst("X-Usuario");

            rolRecibido = exchange.getRequestHeaders()
                    .getFirst("X-Rol");

            datosRecibidos = new String(
                    exchange.getRequestBody().readAllBytes(),
                    StandardCharsets.UTF_8);

            byte[] respuesta = cuerpo.getBytes(
                    StandardCharsets.UTF_8);

            exchange.getResponseHeaders().set(
                    "Content-Type", "application/json");

            if (codigo == 204) {

                exchange.sendResponseHeaders(204, -1);

            } else {

                exchange.sendResponseHeaders(
                        codigo, respuesta.length);

                exchange.getResponseBody().write(respuesta);
            }

            exchange.close();
        });

        servidor.start();

        servicio = new RolesServiceHttp(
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
    void listaRoles() throws Exception {

        cuerpo = "[" + ROL_JSON + "]";

        var roles = servicio.listar(admin);

        assertEquals(1, roles.size());
        assertEquals("Supervisor", roles.get(0).nombre());

        assertEquals("GET", metodoRecibido);
        assertEquals("/roles", rutaRecibida);
        assertEquals("admin", usuarioRecibido);
        assertEquals("ADMINISTRADOR", rolRecibido);
    }

    @Test
    void aceptaListadoVacio() throws Exception {

        cuerpo = "[]";

        assertTrue(servicio.listar(admin).isEmpty());
    }

    @Test
    void consultaRol() throws Exception {

        RolSistema rol = servicio.consultar(admin, 5);

        assertEquals(5, rol.id());
        assertNotNull(rol.fechaModificacion());

        assertEquals("/roles/5", rutaRecibida);
        assertEquals("GET", metodoRecibido);
    }

    @Test
    void creaRol() throws Exception {

        codigo = 201;

        RolSistema rol = servicio.crear(admin,
                new DatosRol("Supervisor", "Descripción"));

        assertEquals("Supervisor", rol.nombre());
        assertEquals("POST", metodoRecibido);
        assertTrue(datosRecibidos.contains("Supervisor"));
    }

    @Test
    void modificaRol() throws Exception {

        cuerpo = ROL_JSON.replace("Supervisor", "Gestor");

        RolSistema rol = servicio.modificar(admin, 5,
                new DatosRol("Gestor", "Descripción"));

        assertEquals("Gestor", rol.nombre());
        assertEquals("PUT", metodoRecibido);
        assertEquals("/roles/5", rutaRecibida);
    }

    @Test
    void desactivaRol() throws Exception {

        codigo = 204;

        servicio.desactivar(admin, 5);

        assertEquals("DELETE", metodoRecibido);
        assertEquals("/roles/5", rutaRecibida);
    }

    @Test
    void gestionaError400() {

        codigo = 400;
        cuerpo = "{\"mensaje\":\"Datos incorrectos\"}";

        var error = assertThrows(
                IllegalArgumentException.class,
                () -> servicio.crear(admin,
                        new DatosRol("", "")));

        assertEquals("Datos incorrectos", error.getMessage());
    }

    @Test
    void gestionaError403() {

        codigo = 403;
        cuerpo = "{\"mensaje\":\"Sin permiso\"}";

        assertThrows(SinPermisoException.class,
                () -> servicio.listar(admin));
    }

    @Test
    void gestionaError404() {

        codigo = 404;

        assertThrows(NoSuchElementException.class,
                () -> servicio.consultar(admin, 999));
    }

    @Test
    void gestionaError409() {

        codigo = 409;
        cuerpo = "{\"mensaje\":\"Rol duplicado\"}";

        assertThrows(IllegalArgumentException.class,
                () -> servicio.crear(admin,
                        new DatosRol("Supervisor", "")));
    }

    @Test
    void gestionaError500() {

        codigo = 500;
        cuerpo = "Error del servidor";

        var error = assertThrows(
                ServicioNoDisponibleException.class,
                () -> servicio.listar(admin));

        assertEquals("Error HTTP 500", error.getMessage());
    }

    @Test
    void rechazaRespuestaInvalida() {

        cuerpo = "{";

        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.consultar(admin, 5));
    }

    @Test
    void rechazaRolIncompleto() {

        cuerpo = "{}";

        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.consultar(admin, 5));
    }

    @Test
    void rechazaListadoNulo() {

        cuerpo = "null";

        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.listar(admin));
    }

    @Test
    void rechazaListadoInvalido() {

        cuerpo = "[{}]";

        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.listar(admin));
    }

    @Test
    void rechazaFechaInvalida() {

        cuerpo = ROL_JSON.replace(
                "2026-12-03T12:00:00", "invalida");

        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.consultar(admin, 5));
    }

    @Test
    void rechazaIdentificadorInvalido() {

        assertThrows(IllegalArgumentException.class,
                () -> servicio.consultar(admin, 0));
    }

    @Test
    void rechazaDatosNulos() {

        assertThrows(IllegalArgumentException.class,
                () -> servicio.crear(admin, null));

        assertThrows(IllegalArgumentException.class,
                () -> servicio.modificar(admin, 5, null));
    }

    @Test
    void rechazaUsuarioSinPermiso() {

        assertThrows(SinPermisoException.class,
                () -> servicio.listar(null));

        assertThrows(SinPermisoException.class,
                () -> servicio.listar(
                        new Usuario("medico", Rol.MEDICO)));

        assertThrows(SinPermisoException.class,
                () -> servicio.listar(
                        new Usuario("", Rol.ADMINISTRADOR)));

        assertThrows(SinPermisoException.class,
                () -> servicio.listar(
                        new Usuario(null, Rol.ADMINISTRADOR)));
    }

    @Test
    void gestionaServidorNoDisponible() {

        servidor.stop(0);
        servidor = null;

        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.listar(admin));
    }

    @Test
    void rechazaDireccionVacia() {

        assertThrows(IllegalArgumentException.class,
                () -> new RolesServiceHttp(" "));

        assertThrows(IllegalArgumentException.class,
                () -> new RolesServiceHttp(null));
    }
}