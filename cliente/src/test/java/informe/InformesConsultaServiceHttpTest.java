package informe;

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
import org.junit.jupiter.params.provider.ValueSource;

import com.sun.net.httpserver.HttpServer;

import paciente.Rol;
import paciente.ServicioNoDisponibleException;
import paciente.Usuario;

/**
 * CU16 - Cliente: el cliente HTTP usa las rutas de consulta de informes (D-051).
 * Un servidor HTTP de prueba registra la petición recibida y devuelve la respuesta preparada.
 */
class InformesConsultaServiceHttpTest {

    private static final Usuario MEDICO = new Usuario("drlopez", Rol.MEDICO);
    private static final String INFORME = "{\"id\":2,\"solicitudId\":6,\"pacienteId\":101,\"tipoPruebaId\":3,"
            + "\"hallazgos\":\"Nódulo\",\"conclusion\":\"Baja sospecha\",\"recomendaciones\":\"Control\","
            + "\"realizadoPor\":\"dr.lopez\",\"fechaCreacion\":\"2026-11-30T10:00:00\"}";

    private HttpServer servidor;
    private InformesServiceHttp servicio;
    private volatile int estado;
    private volatile String respuesta;
    private volatile String metodoRecibido;
    private volatile String rutaRecibida;
    private volatile String consultaRecibida;
    private volatile String rolRecibido;

    @BeforeEach
    void setUp() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/", exchange -> {
            metodoRecibido = exchange.getRequestMethod();
            rutaRecibida = exchange.getRequestURI().getPath();
            consultaRecibida = exchange.getRequestURI().getQuery();
            rolRecibido = exchange.getRequestHeaders().getFirst("X-Rol");
            byte[] bytes = respuesta.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(estado, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        servidor.start();
        servicio = new InformesServiceHttp("http://127.0.0.1:" + servidor.getAddress().getPort());
    }

    @AfterEach
    void tearDown() {
        servidor.stop(0);
    }

    // ---- Lista de informes de un paciente ----

    @Test
    @DisplayName("Listar los informes hace GET /informes?pacienteId= con las cabeceras del usuario")
    void listarPorPaciente() {
        // Preparar
        estado = 200;
        respuesta = "[{\"id\":2,\"solicitudId\":6,\"tipoPruebaId\":3,\"realizadoPor\":\"dr.lopez\","
                + "\"fechaCreacion\":\"2026-11-30T10:00:00\"},"
                + "{\"id\":1,\"solicitudId\":5,\"tipoPruebaId\":1,\"realizadoPor\":\"dra.garcia\"}]";
        // Ejecutar
        List<ResumenInforme> lista = servicio.listarPorPaciente(MEDICO, 101);
        // Comprobar
        assertAll(
                () -> assertEquals("GET", metodoRecibido),
                () -> assertEquals("/informes", rutaRecibida),
                () -> assertEquals("pacienteId=101", consultaRecibida),
                () -> assertEquals("MEDICO", rolRecibido),
                () -> assertEquals(new ResumenInforme(2, 6, 3, "dr.lopez", LocalDateTime.of(2026, 11, 30, 10, 0)),
                        lista.get(0)),
                () -> assertNull(lista.get(1).fechaCreacion()));
    }

    @Test
    @DisplayName("Un paciente sin informes devuelve una lista vacía")
    void listaVacia() {
        // Preparar
        estado = 200;
        respuesta = "[]";
        // Ejecutar y comprobar
        assertTrue(servicio.listarPorPaciente(MEDICO, 105).isEmpty());
    }

    @ParameterizedTest(name = "respuesta {0} no es válida")
    @ValueSource(strings = {"null", "[null]", "{roto", "[{\"fechaCreacion\":\"no-es-fecha\"}]"})
    @DisplayName("Una lista recibida que no es válida da un error de servicio")
    void listaNoValida(String cuerpo) {
        // Preparar
        estado = 200;
        respuesta = cuerpo;
        // Ejecutar
        ServicioNoDisponibleException e = assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.listarPorPaciente(MEDICO, 101));
        // Comprobar
        assertEquals("La lista de informes recibida no es válida", e.getMessage());
    }

    // ---- Informe completo ----

    @Test
    @DisplayName("Consultar un informe hace GET /informes/{id} y devuelve el informe completo")
    void consultarInforme() {
        // Preparar
        estado = 200;
        respuesta = INFORME;
        // Ejecutar
        InformePrueba informe = servicio.consultar(MEDICO, 2);
        // Comprobar
        assertAll(
                () -> assertEquals("GET", metodoRecibido),
                () -> assertEquals("/informes/2", rutaRecibida),
                () -> assertNull(consultaRecibida),
                () -> assertEquals(new InformePrueba(2, 6, 101, 3, "Nódulo", "Baja sospecha", "Control",
                        "dr.lopez", LocalDateTime.of(2026, 11, 30, 10, 0)), informe));
    }

    @ParameterizedTest(name = "respuesta {0} no es válida")
    @ValueSource(strings = {"null", "{\"id\":0}", "{roto"})
    @DisplayName("Un informe recibido incompleto da un error de servicio")
    void informeNoValido(String cuerpo) {
        // Preparar
        estado = 200;
        respuesta = cuerpo;
        // Ejecutar
        ServicioNoDisponibleException e = assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.consultar(MEDICO, 2));
        // Comprobar
        assertEquals("El informe recibido no es válido", e.getMessage());
    }

    // ---- Errores ----

    @ParameterizedTest(name = "HTTP {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
        "400 | java.lang.IllegalArgumentException     | El identificador no es válido.",
        "403 | java.lang.SecurityException            | No tienes permiso para consultar informes.",
        "404 | java.util.NoSuchElementException       | No se ha encontrado el paciente o el informe.",
        "500 | paciente.ServicioNoDisponibleException | No se pudo completar la operación. Error HTTP: 500"
    })
    @DisplayName("Cada código de error al consultar se traduce en su excepción y su mensaje")
    void erroresAlConsultar(int codigo, Class<? extends Throwable> excepcion, String mensaje) {
        // Preparar
        estado = codigo;
        respuesta = "{\"error\":\"X\"}";
        // Ejecutar
        Throwable enLista = assertThrows(excepcion, () -> servicio.listarPorPaciente(MEDICO, 101));
        Throwable enInforme = assertThrows(excepcion, () -> servicio.consultar(MEDICO, 2));
        // Comprobar
        assertAll(
                () -> assertEquals(mensaje, enLista.getMessage()),
                () -> assertEquals(mensaje, enInforme.getMessage()));
    }

    @ParameterizedTest(name = "id {0}")
    @ValueSource(longs = {0, -1})
    @DisplayName("Un id cero o negativo no se envía al servidor (valores límite)")
    void idNoValidoNoSeEnvia(long id) {
        assertAll(
                () -> assertEquals("El identificador no es válido.", assertThrows(IllegalArgumentException.class,
                        () -> servicio.listarPorPaciente(MEDICO, id)).getMessage()),
                () -> assertThrows(IllegalArgumentException.class, () -> servicio.consultar(MEDICO, id)),
                () -> assertNull(metodoRecibido));
    }

    @Test
    @DisplayName("Si el servidor no responde se lanza ServicioNoDisponibleException")
    void servidorCaido() {
        // Preparar
        servidor.stop(0);
        // Ejecutar y comprobar
        assertThrows(ServicioNoDisponibleException.class, () -> servicio.consultar(MEDICO, 2));
    }
}
