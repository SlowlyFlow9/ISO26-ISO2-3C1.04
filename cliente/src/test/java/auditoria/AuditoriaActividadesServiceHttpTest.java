package auditoria;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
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
 * CU40 - Cliente: el cliente HTTP usa la ruta de la auditoría de actividades (D-067).
 * Un servidor HTTP de prueba registra la petición recibida y devuelve la respuesta preparada.
 */
class AuditoriaActividadesServiceHttpTest {

    private static final Usuario ADMINISTRADOR = new Usuario("admin", Rol.ADMINISTRADOR);
    private static final String ACTIVIDAD = "[{\"id\":9,\"usuario\":\"lucia\",\"rol\":\"MEDICO\","
            + "\"fechaHora\":\"2026-12-09T10:00:05\",\"operacion\":\"BAJA\",\"recurso\":\"/roles\","
            + "\"recursoId\":5,\"resultado\":\"DENEGADA\"}]";

    private HttpServer servidor;
    private AuditoriaActividadesServiceHttp servicio;
    private volatile int estado;
    private volatile String respuesta;
    private volatile String metodoRecibido;
    private volatile String rutaRecibida;
    private volatile String consultaRecibida;
    private volatile String usuarioRecibido;
    private volatile String rolRecibido;

    @BeforeEach
    void setUp() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/", exchange -> {
            metodoRecibido = exchange.getRequestMethod();
            rutaRecibida = exchange.getRequestURI().getPath();
            consultaRecibida = exchange.getRequestURI().getRawQuery();
            usuarioRecibido = exchange.getRequestHeaders().getFirst("X-Usuario");
            rolRecibido = exchange.getRequestHeaders().getFirst("X-Rol");
            byte[] bytes = respuesta.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(estado, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        servidor.start();
        servicio = new AuditoriaActividadesServiceHttp("http://127.0.0.1:" + servidor.getAddress().getPort() + "/");
        estado = 200;
        respuesta = ACTIVIDAD;
    }

    @AfterEach
    void tearDown() {
        servidor.stop(0);
    }

    // ---- Consulta ----

    @Test
    @DisplayName("Sin filtros hace GET /auditoria/actividades sin parámetros y con las cabeceras del usuario")
    void consultarSinFiltros() {
        // Ejecutar
        List<ActividadUsuario> lista = servicio.consultar(ADMINISTRADOR, FiltroActividades.sinFiltros());
        // Comprobar
        assertAll(
                () -> assertEquals("GET", metodoRecibido),
                () -> assertEquals("/auditoria/actividades", rutaRecibida),
                () -> assertNull(consultaRecibida),
                () -> assertEquals("admin", usuarioRecibido),
                () -> assertEquals("ADMINISTRADOR", rolRecibido),
                () -> assertEquals(new ActividadUsuario(9, "lucia", "MEDICO", LocalDateTime.of(2026, 12, 9, 10, 0, 5),
                        OperacionActividad.BAJA, "/roles", 5L, ResultadoActividad.DENEGADA), lista.get(0)));
    }

    @Test
    @DisplayName("Un filtro nulo equivale a no filtrar")
    void filtroNulo() {
        // Ejecutar
        servicio.consultar(ADMINISTRADOR, null);
        // Comprobar
        assertNull(consultaRecibida);
    }

    @Test
    @DisplayName("Los filtros se envían como parámetros codificados y las fechas en formato ISO")
    void consultarConFiltros() {
        // Ejecutar
        servicio.consultar(ADMINISTRADOR, new FiltroActividades("lucía g", "/pacientes",
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 9)));
        // Comprobar
        assertEquals("usuario=luc%C3%ADa+g&recurso=%2Fpacientes&desde=2026-12-01&hasta=2026-12-09", consultaRecibida);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', value = {
        "solo usuario | lucia | ''         | usuario=lucia",
        "solo recurso | ''    | /roles     | recurso=%2Froles",
        "con espacios | '  '  | ' /roles ' | recurso=%2Froles"
    })
    @DisplayName("Solo se envían los filtros que tienen valor, sin espacios alrededor")
    void soloFiltrosConValor(String caso, String usuario, String recurso, String esperado) {
        assertEquals("?" + esperado, AuditoriaActividadesServiceHttp.consulta(
                new FiltroActividades(usuario, recurso, null, null)));
    }

    @Test
    @DisplayName("Una lista vacía se devuelve vacía")
    void listaVacia() {
        // Preparar
        respuesta = "[]";
        // Ejecutar y comprobar
        assertTrue(servicio.consultar(ADMINISTRADOR, null).isEmpty());
    }

    // ---- Errores ----

    @ParameterizedTest(name = "HTTP {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
        "400 | java.lang.IllegalArgumentException     | Los filtros de la consulta no son válidos.",
        "403 | java.lang.SecurityException            | No tienes permiso para consultar la auditoría de actividades.",
        "500 | paciente.ServicioNoDisponibleException | No se pudo completar la operación. Error HTTP: 500"
    })
    @DisplayName("Cada código de error del servidor se traduce en su excepción y su mensaje")
    void errores(int codigo, Class<? extends Throwable> excepcion, String mensaje) {
        // Preparar
        estado = codigo;
        respuesta = "{\"error\":\"X\"}";
        // Ejecutar
        Throwable e = assertThrows(excepcion, () -> servicio.consultar(ADMINISTRADOR, null));
        // Comprobar
        assertEquals(mensaje, e.getMessage());
    }

    @ParameterizedTest(name = "respuesta {0}")
    @ValueSource(strings = {"null", "[null]", "{roto", "[{\"fechaHora\":\"no-es-fecha\"}]"})
    @DisplayName("Una respuesta que no es válida da un error de servicio")
    void respuestaNoValida(String cuerpo) {
        // Preparar
        respuesta = cuerpo;
        // Ejecutar
        ServicioNoDisponibleException e = assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.consultar(ADMINISTRADOR, null));
        // Comprobar
        assertEquals("El registro de actividades recibido no es válido", e.getMessage());
    }

    @Test
    @DisplayName("Un usuario no válido no se envía al servidor")
    void usuarioNoValido() {
        assertAll(
                () -> assertThrows(IllegalArgumentException.class, () -> servicio.consultar(null, null)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> servicio.consultar(new Usuario(" ", Rol.ADMINISTRADOR), null)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> servicio.consultar(new Usuario("admin", null), null)),
                () -> assertNull(metodoRecibido));
    }

    @Test
    @DisplayName("Si el servidor no responde se lanza ServicioNoDisponibleException")
    void servidorCaido() {
        // Preparar
        servidor.stop(0);
        // Ejecutar
        ServicioNoDisponibleException e = assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.consultar(ADMINISTRADOR, null));
        // Comprobar
        assertEquals("No se pudo conectar con el servidor", e.getMessage());
    }

    @ParameterizedTest(name = "dirección \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    @DisplayName("La dirección del servidor es obligatoria")
    void direccionObligatoria(String direccion) {
        assertThrows(IllegalArgumentException.class, () -> new AuditoriaActividadesServiceHttp(direccion));
    }
}
