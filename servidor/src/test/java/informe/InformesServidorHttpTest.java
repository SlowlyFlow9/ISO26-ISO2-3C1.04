package informe;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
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

import paciente.PacientesRepositorioMemoria;
import paciente.PacientesServiceImpl;
import paciente.PacientesServidorHttp;
import paciente.Usuario;
import solicitud.EstadoSolicitud;
import solicitud.Prioridad;
import solicitud.SolicitudPrueba;
import solicitud.SolicitudesRepositorioMemoria;

/** CU15 - Servidor: rutas HTTP de la creación de informes (D-050). */
class InformesServidorHttpTest {

    private static final LocalDateTime FECHA = LocalDateTime.of(2026, 11, 20, 9, 0);
    private static final String INFORME =
            "{\"solicitudId\":1,\"hallazgos\":\"Nódulo\",\"conclusion\":\"Control\"}";

    private final HttpClient http = HttpClient.newHttpClient();
    private HttpServer servidor;
    private InformesRepositorioMemoria informes;

    @BeforeEach
    void setUp() throws Exception {
        SolicitudesRepositorioMemoria solicitudes = new SolicitudesRepositorioMemoria();
        informes = new InformesRepositorioMemoria();
        servidor = PacientesServidorHttp.iniciar(new PacientesServiceImpl(new PacientesRepositorioMemoria()), 0);
        InformesServidorHttp.registrar(servidor,
                new InformesServiceImpl(solicitudes, informes, new PacientesRepositorioMemoria()));

        solicitudes.guardar(new SolicitudPrueba(1, 10, 7, 3, "Dolor", "Descartar",
                Prioridad.ORDINARIA, FECHA, EstadoSolicitud.REALIZADA));
        solicitudes.guardar(new SolicitudPrueba(2, 20, 7, 4, "Tos", "Neumonía",
                Prioridad.URGENTE, FECHA, EstadoSolicitud.CITADA));
    }

    @AfterEach
    void tearDown() {
        servidor.stop(0);
    }

    private HttpResponse<String> pedir(String metodo, String ruta, String cuerpo, String rol) throws Exception {
        HttpRequest.Builder peticion = HttpRequest.newBuilder(
                URI.create("http://localhost:" + servidor.getAddress().getPort() + ruta))
                .header("Content-Type", "application/json")
                .method(metodo, cuerpo == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(cuerpo));
        if (rol != null) {
            peticion.header("X-Usuario", "drlopez").header("X-Rol", rol);
        }
        return http.send(peticion.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> pedir(String metodo, String ruta, String cuerpo) throws Exception {
        return pedir(metodo, ruta, cuerpo, "MEDICO");
    }

    // ---- Consultar pendientes ----

    @Test
    @DisplayName("GET /informes/pendientes devuelve las solicitudes realizadas sin informe, sin datos clínicos")
    void listarPendientes() throws Exception {
        // Ejecutar
        HttpResponse<String> r = pedir("GET", "/informes/pendientes", null);
        // Comprobar
        assertAll(
                () -> assertEquals(200, r.statusCode()),
                () -> assertEquals("[{\"solicitudId\":1,\"pacienteId\":10,\"tipoPruebaId\":3,"
                        + "\"fechaSolicitud\":\"2026-11-20T09:00\"}]", r.body()),
                () -> assertTrue(r.headers().firstValue("Content-Type").orElse("").startsWith("application/json")));
    }

    // ---- Crear informe ----

    @Test
    @DisplayName("POST /informes crea el informe, devuelve 201 y la prueba deja de estar pendiente")
    void crearInforme() throws Exception {
        // Ejecutar
        HttpResponse<String> creado = pedir("POST", "/informes", INFORME);
        HttpResponse<String> pendientes = pedir("GET", "/informes/pendientes", null);
        // Comprobar
        assertAll(
                () -> assertEquals(201, creado.statusCode()),
                () -> assertTrue(creado.body().contains("\"id\":1")),
                () -> assertTrue(creado.body().contains("\"pacienteId\":10")),
                () -> assertTrue(creado.body().contains("\"realizadoPor\":\"drlopez\"")),
                () -> assertEquals("Nódulo", informes.buscarPorSolicitud(1).orElseThrow().hallazgos()),
                () -> assertEquals("[]", pendientes.body()));
    }

    @Test
    @DisplayName("La ruta con barra final también crea el informe")
    void crearConBarraFinal() throws Exception {
        assertEquals(201, pedir("POST", "/informes/", INFORME).statusCode());
    }

    @ParameterizedTest(name = "cuerpo: {0}")
    @ValueSource(strings = {
        "",
        "{roto",
        "{\"hallazgos\":\"H\",\"conclusion\":\"C\"}",
        "{\"solicitudId\":\"abc\",\"hallazgos\":\"H\",\"conclusion\":\"C\"}",
        "{\"solicitudId\":1,\"conclusion\":\"C\"}",
        "{\"solicitudId\":1,\"hallazgos\":\"H\",\"conclusion\":\"  \"}"})
    @DisplayName("Un informe con datos no válidos devuelve 400 y no se guarda")
    void datosNoValidos(String cuerpo) throws Exception {
        // Ejecutar
        HttpResponse<String> r = pedir("POST", "/informes", cuerpo);
        // Comprobar
        assertAll(
                () -> assertEquals(400, r.statusCode()),
                () -> assertEquals("{\"error\":\"DATOS_INVALIDOS\"}", r.body()),
                () -> assertTrue(informes.buscarPorSolicitud(1).isEmpty()));
    }

    @Test
    @DisplayName("Una conclusión de 2000 caracteres se acepta y una de 2001 devuelve 400 (valores límite)")
    void limiteDeLongitud() throws Exception {
        // Preparar
        String largo = "{\"solicitudId\":1,\"hallazgos\":\"H\",\"conclusion\":\"" + "c".repeat(2001) + "\"}";
        String justo = "{\"solicitudId\":1,\"hallazgos\":\"H\",\"conclusion\":\"" + "c".repeat(2000) + "\"}";
        // Ejecutar y comprobar (en este orden: el de 2001 no debe guardar nada)
        assertAll(
                () -> assertEquals(400, pedir("POST", "/informes", largo).statusCode()),
                () -> assertEquals(201, pedir("POST", "/informes", justo).statusCode()));
    }

    @Test
    @DisplayName("Una solicitud citada o ya informada devuelve 409 y una inexistente 404")
    void conflictoYNoEncontrado() throws Exception {
        // Preparar
        pedir("POST", "/informes", INFORME);
        // Ejecutar y comprobar
        assertAll(
                () -> assertEquals(409, pedir("POST", "/informes", INFORME).statusCode()),
                () -> assertEquals("{\"error\":\"ESTADO_NO_PERMITIDO\"}",
                        pedir("POST", "/informes", "{\"solicitudId\":2,\"hallazgos\":\"H\",\"conclusion\":\"C\"}").body()),
                () -> assertEquals(404,
                        pedir("POST", "/informes", "{\"solicitudId\":99,\"hallazgos\":\"H\",\"conclusion\":\"C\"}").statusCode()));
    }

    // ---- Rutas, métodos y permisos ----

    @ParameterizedTest(name = "{0} {1} -> {2}")
    @CsvSource({
        "PUT,    /informes/pendientes, 405",
        "POST,   /informes/pendientes, 405",
        "PUT,    /informes,            405",
        "DELETE, /informes,            405",
        "GET,    /informesx,           404"
    })
    @DisplayName("Un método no permitido devuelve 405 y una ruta desconocida 404")
    void metodosYRutas(String metodo, String ruta, int esperado) throws Exception {
        assertEquals(esperado, pedir(metodo, ruta, null).statusCode());
    }

    @ParameterizedTest(name = "rol {0}")
    @ValueSource(strings = {"PACIENTE", "PERSONAL_ADMINISTRATIVO", "ADMINISTRADOR", "OTRO"})
    @DisplayName("Sin rol de médico las rutas devuelven 403 y no se guarda nada")
    void sinPermiso(String rol) throws Exception {
        assertAll(
                () -> assertEquals(403, pedir("GET", "/informes/pendientes", null, rol).statusCode()),
                () -> assertEquals("{\"error\":\"SIN_PERMISO\"}", pedir("POST", "/informes", INFORME, rol).body()),
                () -> assertTrue(informes.buscarPorSolicitud(1).isEmpty()));
    }

    @Test
    @DisplayName("Sin cabeceras de usuario se devuelve 403")
    void sinCabeceras() throws Exception {
        assertEquals(403, pedir("GET", "/informes/pendientes", null, null).statusCode());
    }

    @Test
    @DisplayName("Un error inesperado del servicio devuelve 500")
    void errorInterno() throws Exception {
        // Preparar: un servicio que falla de forma inesperada en otro servidor
        HttpServer otro = PacientesServidorHttp.iniciar(new PacientesServiceImpl(new PacientesRepositorioMemoria()), 0);
        InformesServidorHttp.registrar(otro, new InformesService() {
            @Override
            public List<SolicitudPendienteInforme> consultarPendientes(Usuario solicitante) {
                throw new IllegalStateException("Fallo inesperado");
            }

            @Override
            public InformePrueba crear(Usuario solicitante, DatosCreacionInforme datos) {
                throw new IllegalStateException("Fallo inesperado");
            }

            @Override
            public List<ResumenInforme> listarPorPaciente(Usuario solicitante, long pacienteId) {
                throw new IllegalStateException("Fallo inesperado");
            }

            @Override
            public InformePrueba consultar(Usuario solicitante, long informeId) {
                throw new IllegalStateException("Fallo inesperado");
            }
        });
        try {
            // Ejecutar
            HttpResponse<String> r = http.send(HttpRequest.newBuilder(URI.create(
                    "http://localhost:" + otro.getAddress().getPort() + "/informes/pendientes"))
                    .header("X-Usuario", "drlopez").header("X-Rol", "MEDICO").build(),
                    HttpResponse.BodyHandlers.ofString());
            // Comprobar
            assertAll(
                    () -> assertEquals(500, r.statusCode()),
                    () -> assertEquals("{\"error\":\"ERROR_INTERNO\"}", r.body()));
        } finally {
            otro.stop(0);
        }
    }

    @Test
    @DisplayName("Registrar las rutas exige un servidor y un servicio")
    void registrarObligatorios() {
        assertAll(
                () -> assertThrows(IllegalArgumentException.class, () -> InformesServidorHttp.registrar(null, null)),
                () -> assertThrows(IllegalArgumentException.class, () -> InformesServidorHttp.registrar(servidor, null)));
    }
}
