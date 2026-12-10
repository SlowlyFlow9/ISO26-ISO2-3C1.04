package permiso;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import com.sun.net.httpserver.HttpServer;

import paciente.Rol;
import paciente.ServicioNoDisponibleException;
import paciente.Usuario;

/**
 * CU39 - Cliente: el cliente HTTP usa las rutas de la gestión de permisos (D-066).
 * Un servidor HTTP de prueba registra la petición recibida y devuelve la respuesta preparada.
 */
class PermisosServiceHttpTest {

    private static final Usuario ADMINISTRADOR = new Usuario("admin", Rol.ADMINISTRADOR);

    private HttpServer servidor;
    private PermisosServiceHttp servicio;
    private volatile int estado;
    private volatile String respuesta;
    private volatile String metodoRecibido;
    private volatile String rutaRecibida;
    private volatile String cuerpoRecibido;
    private volatile String usuarioRecibido;
    private volatile String rolRecibido;

    @BeforeEach
    void setUp() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/", exchange -> {
            metodoRecibido = exchange.getRequestMethod();
            rutaRecibida = exchange.getRequestURI().getPath();
            usuarioRecibido = exchange.getRequestHeaders().getFirst("X-Usuario");
            rolRecibido = exchange.getRequestHeaders().getFirst("X-Rol");
            cuerpoRecibido = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            byte[] bytes = respuesta.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(estado, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        servidor.start();
        servicio = new PermisosServiceHttp("http://127.0.0.1:" + servidor.getAddress().getPort() + "/");
    }

    @AfterEach
    void tearDown() {
        servidor.stop(0);
    }

    private void responder(int codigo, String cuerpo) {
        estado = codigo;
        respuesta = cuerpo;
    }

    // ---- Consultas ----

    @Test
    @DisplayName("El catálogo se pide con GET /permisos y las cabeceras del usuario")
    void consultarCatalogo() {
        // Preparar
        responder(200, "[{\"codigo\":\"INFORMES_CREAR\",\"nombre\":\"Crear informes\",\"descripcion\":\"D\"}]");
        // Ejecutar
        List<Permiso> catalogo = servicio.consultarCatalogo(ADMINISTRADOR);
        // Comprobar
        assertAll(
                () -> assertEquals("GET", metodoRecibido),
                () -> assertEquals("/permisos", rutaRecibida),
                () -> assertEquals("admin", usuarioRecibido),
                () -> assertEquals("ADMINISTRADOR", rolRecibido),
                () -> assertEquals(List.of(new Permiso("INFORMES_CREAR", "Crear informes", "D")), catalogo));
    }

    @Test
    @DisplayName("Los permisos de un rol se piden con GET /permisos/roles/{rolId}")
    void consultarPermisosDeRol() {
        // Preparar
        responder(200, "[\"A\",\"B\"]");
        // Ejecutar
        List<String> permisos = servicio.consultarPermisosDeRol(ADMINISTRADOR, 5);
        // Comprobar
        assertAll(
                () -> assertEquals("GET", metodoRecibido),
                () -> assertEquals("/permisos/roles/5", rutaRecibida),
                () -> assertEquals(List.of("A", "B"), permisos));
    }

    @Test
    @DisplayName("El historial se pide con GET /permisos/roles/{rolId}/historial")
    void consultarHistorial() {
        // Preparar
        responder(200, "[{\"id\":1,\"rolId\":5,\"permisosAnteriores\":[],\"permisosNuevos\":[\"A\"],"
                + "\"realizadoPor\":\"admin\",\"fechaCambio\":\"2026-12-09T10:00:00\"}]");
        // Ejecutar
        List<CambioPermisos> historial = servicio.consultarHistorial(ADMINISTRADOR, 5);
        // Comprobar
        assertAll(
                () -> assertEquals("/permisos/roles/5/historial", rutaRecibida),
                () -> assertEquals(new CambioPermisos(1, 5, List.of(), List.of("A"), "admin",
                        LocalDateTime.of(2026, 12, 9, 10, 0)), historial.get(0)));
    }

    // ---- Asignar ----

    @Test
    @DisplayName("Asignar permisos hace PUT /permisos/roles/{rolId} con la lista en JSON")
    void asignarPermisos() {
        // Preparar
        responder(200, "[\"A\"]");
        // Ejecutar
        List<String> asignados = servicio.asignarPermisos(ADMINISTRADOR, 5, new DatosPermisos(List.of("A")));
        // Comprobar
        assertAll(
                () -> assertEquals("PUT", metodoRecibido),
                () -> assertEquals("/permisos/roles/5", rutaRecibida),
                () -> assertEquals("{\"permisos\":[\"A\"]}", cuerpoRecibido),
                () -> assertEquals(List.of("A"), asignados));
    }

    @Test
    @DisplayName("Asignar una lista vacía envía la lista vacía (retira todos los permisos)")
    void asignarListaVacia() {
        // Preparar
        responder(200, "[]");
        // Ejecutar
        List<String> asignados = servicio.asignarPermisos(ADMINISTRADOR, 5, new DatosPermisos(List.of()));
        // Comprobar
        assertAll(
                () -> assertEquals("{\"permisos\":[]}", cuerpoRecibido),
                () -> assertTrue(asignados.isEmpty()));
    }

    @Test
    @DisplayName("Sin datos o sin lista de permisos no se envía nada")
    void asignarSinDatos() {
        assertAll(
                () -> assertThrows(IllegalArgumentException.class,
                        () -> servicio.asignarPermisos(ADMINISTRADOR, 5, null)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> servicio.asignarPermisos(ADMINISTRADOR, 5, new DatosPermisos(null))),
                () -> assertNull(metodoRecibido));
    }

    // ---- Errores ----

    @ParameterizedTest(name = "HTTP {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
        "400 | java.lang.IllegalArgumentException     | Los permisos indicados no son válidos o no hay cambios.",
        "403 | java.lang.SecurityException            | No tienes permiso para gestionar permisos.",
        "404 | java.util.NoSuchElementException       | No se ha encontrado el rol.",
        "409 | java.lang.IllegalStateException        | Los permisos de un rol básico o inactivo no se pueden modificar.",
        "500 | paciente.ServicioNoDisponibleException | No se pudo completar la operación. Error HTTP: 500"
    })
    @DisplayName("Cada código de error del servidor se traduce en su excepción y su mensaje")
    void errores(int codigo, Class<? extends Throwable> excepcion, String mensaje) {
        // Preparar
        responder(codigo, "{\"error\":\"X\"}");
        // Ejecutar
        Throwable e = assertThrows(excepcion,
                () -> servicio.asignarPermisos(ADMINISTRADOR, 5, new DatosPermisos(List.of("A"))));
        // Comprobar
        assertEquals(mensaje, e.getMessage());
    }

    @ParameterizedTest(name = "respuesta {0}")
    @ValueSource(strings = {"null", "[null]", "{roto", "[{\"fechaCambio\":\"no-es-fecha\"}]"})
    @DisplayName("Una respuesta que no es válida da un error de servicio")
    void respuestaNoValida(String cuerpo) {
        // Preparar
        responder(200, cuerpo);
        // Ejecutar
        ServicioNoDisponibleException e = assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.consultarHistorial(ADMINISTRADOR, 5));
        // Comprobar
        assertEquals("El historial de permisos recibido no es válido", e.getMessage());
    }

    @ParameterizedTest(name = "rolId {0}")
    @ValueSource(longs = {0, -1})
    @DisplayName("Un id de rol cero o negativo no se envía al servidor (valores límite)")
    void idNoValido(long rolId) {
        assertAll(
                () -> assertEquals("El identificador del rol no es válido.", assertThrows(IllegalArgumentException.class,
                        () -> servicio.consultarPermisosDeRol(ADMINISTRADOR, rolId)).getMessage()),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> servicio.asignarPermisos(ADMINISTRADOR, rolId, new DatosPermisos(List.of()))),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> servicio.consultarHistorial(ADMINISTRADOR, rolId)),
                () -> assertNull(metodoRecibido));
    }

    @Test
    @DisplayName("Un usuario no válido no se envía al servidor")
    void usuarioNoValido() {
        assertAll(
                () -> assertThrows(IllegalArgumentException.class, () -> servicio.consultarCatalogo(null)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> servicio.consultarCatalogo(new Usuario(" ", Rol.ADMINISTRADOR))),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> servicio.consultarCatalogo(new Usuario("admin", null))),
                () -> assertNull(metodoRecibido));
    }

    @Test
    @DisplayName("Si el servidor no responde se lanza ServicioNoDisponibleException")
    void servidorCaido() {
        // Preparar
        servidor.stop(0);
        // Ejecutar
        ServicioNoDisponibleException e = assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.consultarCatalogo(ADMINISTRADOR));
        // Comprobar
        assertEquals("No se pudo conectar con el servidor", e.getMessage());
    }

    @ParameterizedTest(name = "dirección \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    @DisplayName("La dirección del servidor es obligatoria")
    void direccionObligatoria(String direccion) {
        assertThrows(IllegalArgumentException.class, () -> new PermisosServiceHttp(direccion));
    }
}
