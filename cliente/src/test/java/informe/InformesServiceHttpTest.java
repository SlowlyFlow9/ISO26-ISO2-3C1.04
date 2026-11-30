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
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import com.sun.net.httpserver.HttpServer;

import paciente.Rol;
import paciente.ServicioNoDisponibleException;
import paciente.Usuario;

/**
 * CU15 - Cliente: el cliente HTTP usa las rutas de la creación de informes (D-050).
 * Un servidor HTTP de prueba registra la petición recibida y devuelve la respuesta preparada.
 */
class InformesServiceHttpTest {

    private static final Usuario MEDICO = new Usuario("drlopez", Rol.MEDICO);
    private static final String INFORME = "{\"id\":5,\"solicitudId\":7,\"pacienteId\":70,\"tipoPruebaId\":2,"
            + "\"hallazgos\":\"H\",\"conclusion\":\"C\",\"realizadoPor\":\"drlopez\","
            + "\"fechaCreacion\":\"2026-11-30T10:00:00\"}";

    private HttpServer servidor;
    private InformesServiceHttp servicio;
    private volatile int estado;
    private volatile String respuesta;
    private volatile String metodoRecibido;
    private volatile String rutaRecibida;
    private volatile String cuerpoRecibido;
    private volatile String usuarioRecibido;
    private volatile String rolRecibido;
    private volatile String tipoRecibido;

    @BeforeEach
    void setUp() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/", exchange -> {
            metodoRecibido = exchange.getRequestMethod();
            rutaRecibida = exchange.getRequestURI().getPath();
            usuarioRecibido = exchange.getRequestHeaders().getFirst("X-Usuario");
            rolRecibido = exchange.getRequestHeaders().getFirst("X-Rol");
            tipoRecibido = exchange.getRequestHeaders().getFirst("Content-Type");
            cuerpoRecibido = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            byte[] bytes = respuesta.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(estado, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        servidor.start();
        servicio = new InformesServiceHttp("http://127.0.0.1:" + servidor.getAddress().getPort() + "/");
    }

    @AfterEach
    void tearDown() {
        servidor.stop(0);
    }

    // ---- Consultar pendientes ----

    @Test
    @DisplayName("Consultar las pendientes hace GET /informes/pendientes con las cabeceras del usuario")
    void consultarPendientes() {
        // Preparar
        estado = 200;
        respuesta = "[{\"solicitudId\":7,\"pacienteId\":70,\"tipoPruebaId\":2,\"fechaSolicitud\":\"2026-11-20T09:00:00\"}]";
        // Ejecutar
        List<SolicitudPendienteInforme> lista = servicio.consultarPendientes(MEDICO);
        // Comprobar
        assertAll(
                () -> assertEquals("GET", metodoRecibido),
                () -> assertEquals("/informes/pendientes", rutaRecibida),
                () -> assertEquals("drlopez", usuarioRecibido),
                () -> assertEquals("MEDICO", rolRecibido),
                () -> assertEquals(List.of(new SolicitudPendienteInforme(7, 70, 2,
                        LocalDateTime.of(2026, 11, 20, 9, 0))), lista));
    }

    @Test
    @DisplayName("Una lista vacía se devuelve vacía")
    void consultarListaVacia() {
        // Preparar
        estado = 200;
        respuesta = "[]";
        // Ejecutar y comprobar
        assertTrue(servicio.consultarPendientes(MEDICO).isEmpty());
    }

    @ParameterizedTest(name = "respuesta {0} no es válida")
    @ValueSource(strings = {"null", "[null]", "{roto", "[{\"fechaSolicitud\":\"no-es-fecha\"}]"})
    @DisplayName("Una lista recibida que no es válida da un error de servicio")
    void listaNoValida(String cuerpo) {
        // Preparar
        estado = 200;
        respuesta = cuerpo;
        // Ejecutar
        ServicioNoDisponibleException e = assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.consultarPendientes(MEDICO));
        // Comprobar
        assertEquals("La lista de pruebas pendientes de informe no es válida", e.getMessage());
    }

    // ---- Crear informe ----

    @Test
    @DisplayName("Crear el informe hace POST /informes con el JSON de los datos y lee el 201")
    void crearInforme() {
        // Preparar
        estado = 201;
        respuesta = INFORME;
        // Ejecutar
        InformePrueba informe = servicio.crear(MEDICO, new DatosCreacionInforme(7, "H", "C", null));
        // Comprobar
        assertAll(
                () -> assertEquals("POST", metodoRecibido),
                () -> assertEquals("/informes", rutaRecibida),
                () -> assertEquals("application/json", tipoRecibido),
                () -> assertEquals("{\"solicitudId\":7,\"hallazgos\":\"H\",\"conclusion\":\"C\"}", cuerpoRecibido),
                () -> assertEquals(5, informe.id()),
                () -> assertEquals(70, informe.pacienteId()),
                () -> assertNull(informe.recomendaciones()),
                () -> assertEquals(LocalDateTime.of(2026, 11, 30, 10, 0), informe.fechaCreacion()));
    }

    @ParameterizedTest(name = "respuesta {0} no es válida")
    @ValueSource(strings = {"null", "{\"id\":0}", "{roto"})
    @DisplayName("Una respuesta de creación incompleta da un error de servicio")
    void respuestaCreacionNoValida(String cuerpo) {
        // Preparar
        estado = 201;
        respuesta = cuerpo;
        // Ejecutar
        ServicioNoDisponibleException e = assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.crear(MEDICO, new DatosCreacionInforme(7, "H", "C", null)));
        // Comprobar
        assertEquals("La respuesta de la creación del informe no es válida", e.getMessage());
    }

    @Test
    @DisplayName("Sin datos no se envía nada")
    void crearSinDatos() {
        // Ejecutar
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> servicio.crear(MEDICO, null));
        // Comprobar
        assertAll(
                () -> assertEquals("Faltan los datos del informe", e.getMessage()),
                () -> assertNull(metodoRecibido));
    }

    // ---- Errores del servidor ----

    @ParameterizedTest(name = "HTTP {0} -> {1}")
    @CsvSource(delimiter = '|', value = {
        "400 | java.lang.IllegalArgumentException          | Los datos del informe no son válidos.",
        "403 | java.lang.SecurityException                 | No tienes permiso para crear informes.",
        "404 | java.util.NoSuchElementException            | No se ha encontrado la solicitud de prueba.",
        "409 | java.lang.IllegalStateException             | La prueba no está realizada o ya tiene un informe.",
        "500 | paciente.ServicioNoDisponibleException      | No se pudo completar la operación. Error HTTP: 500",
        "200 | paciente.ServicioNoDisponibleException      | No se pudo completar la operación. Error HTTP: 200"
    })
    @DisplayName("Cada código de error del servidor se traduce en su excepción y su mensaje")
    void erroresAlCrear(int codigo, Class<? extends Throwable> excepcion, String mensaje) {
        // Preparar (un 200 en la creación tampoco es válido: se espera 201)
        estado = codigo;
        respuesta = "{\"error\":\"X\"}";
        // Ejecutar
        Throwable e = assertThrows(excepcion, () -> servicio.crear(MEDICO, new DatosCreacionInforme(7, "H", "C", null)));
        // Comprobar
        assertEquals(mensaje, e.getMessage());
    }

    @Test
    @DisplayName("Un 403 al consultar las pendientes es un error de permiso")
    void sinPermisoAlConsultar() {
        // Preparar
        estado = 403;
        respuesta = "{\"error\":\"SIN_PERMISO\"}";
        // Ejecutar y comprobar
        assertThrows(SecurityException.class, () -> servicio.consultarPendientes(MEDICO));
    }

    @Test
    @DisplayName("Si el servidor no responde se lanza ServicioNoDisponibleException")
    void servidorCaido() {
        // Preparar
        servidor.stop(0);
        // Ejecutar
        ServicioNoDisponibleException e = assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.consultarPendientes(MEDICO));
        // Comprobar
        assertEquals("No se pudo conectar con el servidor", e.getMessage());
    }

    // ---- Datos de entrada del cliente ----

    @Test
    @DisplayName("Un usuario no válido no se envía al servidor")
    void usuarioNoValido() {
        assertAll(
                () -> assertThrows(IllegalArgumentException.class, () -> servicio.consultarPendientes(null)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> servicio.consultarPendientes(new Usuario(" ", Rol.MEDICO))),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> servicio.consultarPendientes(new Usuario(null, Rol.MEDICO))),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> servicio.consultarPendientes(new Usuario("drlopez", null))),
                () -> assertNull(metodoRecibido));
    }

    @ParameterizedTest(name = "dirección \"{0}\" no es válida")
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    @DisplayName("La dirección del servidor es obligatoria")
    void direccionObligatoria(String direccion) {
        assertThrows(IllegalArgumentException.class, () -> new InformesServiceHttp(direccion));
    }

    @Test
    @DisplayName("La dirección sin barra final también funciona")
    void direccionSinBarra() {
        // Preparar
        estado = 200;
        respuesta = "[]";
        InformesServiceHttp sinBarra = new InformesServiceHttp(" http://127.0.0.1:" + servidor.getAddress().getPort() + " ");
        // Ejecutar
        sinBarra.consultarPendientes(MEDICO);
        // Comprobar
        assertEquals("/informes/pendientes", rutaRecibida);
    }
}
