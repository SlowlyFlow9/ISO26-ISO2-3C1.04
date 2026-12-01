package informe;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import com.sun.net.httpserver.HttpServer;

import paciente.Paciente;
import paciente.PacientesRepositorioMemoria;
import paciente.PacientesServiceImpl;
import paciente.PacientesServidorHttp;
import solicitud.SolicitudesRepositorioMemoria;

/** CU16 - Servidor: rutas HTTP de la consulta de informes (D-051). */
class InformesConsultaServidorHttpTest {

    private static final LocalDateTime FECHA = LocalDateTime.of(2026, 11, 30, 10, 0);

    private final HttpClient http = HttpClient.newHttpClient();
    private HttpServer servidor;
    private long ana;
    private long sinInformes;

    @BeforeEach
    void setUp() throws Exception {
        PacientesRepositorioMemoria pacientes = new PacientesRepositorioMemoria();
        InformesRepositorioMemoria informes = new InformesRepositorioMemoria();
        servidor = PacientesServidorHttp.iniciar(new PacientesServiceImpl(pacientes), 0);
        InformesServidorHttp.registrar(servidor,
                new InformesServiceImpl(new SolicitudesRepositorioMemoria(), informes, pacientes));

        ana = paciente(pacientes, "11111111H");
        sinInformes = paciente(pacientes, "22222222J");
        informes.guardar(new InformePrueba(0, 5, ana, 3, "Sin alteraciones", "Normal", null,
                "dra.garcia", FECHA.minusDays(10)));
        informes.guardar(new InformePrueba(0, 6, ana, 4, "Nódulo de 4 mm", "Baja sospecha",
                "Control en 6 meses", "dr.lopez", FECHA));
    }

    @AfterEach
    void tearDown() {
        servidor.stop(0);
    }

    private static long paciente(PacientesRepositorioMemoria pacientes, String dni) {
        Paciente p = new Paciente();
        p.setNombre("Paciente");
        p.setApellidos(dni);
        p.setDni(dni);
        p.setFechaNacimiento(LocalDate.of(2000, 1, 1));
        p.setTelefono("600123456");
        p.setActivo(true);
        p.setFechaAlta(LocalDate.of(2026, 11, 1));
        return pacientes.guardar(p).getId();
    }

    private HttpResponse<String> pedir(String metodo, String ruta, String rol) throws Exception {
        HttpRequest.Builder peticion = HttpRequest.newBuilder(
                URI.create("http://localhost:" + servidor.getAddress().getPort() + ruta))
                .method(metodo, HttpRequest.BodyPublishers.noBody());
        if (rol != null) {
            peticion.header("X-Usuario", "drlopez").header("X-Rol", rol);
        }
        return http.send(peticion.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> pedir(String metodo, String ruta) throws Exception {
        return pedir(metodo, ruta, "MEDICO");
    }

    // ---- GET /informes?pacienteId= ----

    @Test
    @DisplayName("GET /informes?pacienteId= devuelve los resúmenes del paciente, del más reciente al más antiguo")
    void listarPorPaciente() throws Exception {
        // Ejecutar
        HttpResponse<String> r = pedir("GET", "/informes?pacienteId=" + ana);
        // Comprobar
        assertAll(
                () -> assertEquals(200, r.statusCode()),
                () -> assertEquals("[{\"id\":2,\"solicitudId\":6,\"tipoPruebaId\":4,\"realizadoPor\":\"dr.lopez\","
                        + "\"fechaCreacion\":\"2026-11-30T10:00\"},"
                        + "{\"id\":1,\"solicitudId\":5,\"tipoPruebaId\":3,\"realizadoPor\":\"dra.garcia\","
                        + "\"fechaCreacion\":\"2026-11-20T10:00\"}]", r.body()),
                () -> assertTrue(r.headers().firstValue("Content-Type").orElse("").startsWith("application/json")));
    }

    @Test
    @DisplayName("La lista no incluye los textos del informe")
    void listaSinTextos() throws Exception {
        // Ejecutar
        String cuerpo = pedir("GET", "/informes?pacienteId=" + ana).body();
        // Comprobar
        assertAll(
                () -> assertTrue(!cuerpo.contains("hallazgos")),
                () -> assertTrue(!cuerpo.contains("Nódulo")));
    }

    @Test
    @DisplayName("Un paciente sin informes devuelve una lista vacía y la ruta con barra final también funciona")
    void pacienteSinInformes() throws Exception {
        assertAll(
                () -> assertEquals("[]", pedir("GET", "/informes?pacienteId=" + sinInformes).body()),
                () -> assertEquals(200, pedir("GET", "/informes/?pacienteId=" + ana).statusCode()));
    }

    @Test
    @DisplayName("El paciente se lee aunque haya otros parámetros en la consulta")
    void otrosParametros() throws Exception {
        assertEquals(200, pedir("GET", "/informes?orden=fecha&pacienteId=" + ana).statusCode());
    }

    // ---- GET /informes/{id} ----

    @Test
    @DisplayName("GET /informes/{id} devuelve el informe completo")
    void consultarInforme() throws Exception {
        // Ejecutar
        HttpResponse<String> r = pedir("GET", "/informes/2");
        // Comprobar
        assertAll(
                () -> assertEquals(200, r.statusCode()),
                () -> assertTrue(r.body().contains("\"hallazgos\":\"Nódulo de 4 mm\"")),
                () -> assertTrue(r.body().contains("\"conclusion\":\"Baja sospecha\"")),
                () -> assertTrue(r.body().contains("\"recomendaciones\":\"Control en 6 meses\"")),
                () -> assertTrue(r.body().contains("\"pacienteId\":" + ana)));
    }

    // ---- Errores ----

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource({
        "/informes,                   400",
        "/informes?otro=1,            400",
        "/informes?pacienteId=,       400",
        "/informes?pacienteId=abc,    400",
        "/informes?pacienteId=0,      400",
        "/informes?pacienteId=-1,     400",
        "/informes?pacienteId=999,    404",
        "/informes/abc,               400",
        "/informes/0,                 400",
        "/informes/-1,                400",
        "/informes/99,                404",
        "/informes/1/otra,            400"
    })
    @DisplayName("Un id que falta o no es válido devuelve 400 y uno inexistente 404 (valores límite 0 y -1)")
    void errores(String ruta, int esperado) throws Exception {
        // Ejecutar
        HttpResponse<String> r = pedir("GET", ruta);
        // Comprobar
        assertAll(
                () -> assertEquals(esperado, r.statusCode()),
                () -> assertEquals(esperado == 400 ? "{\"error\":\"DATOS_INVALIDOS\"}" : "{\"error\":\"NO_ENCONTRADO\"}",
                        r.body()));
    }

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource({"PUT, /informes", "DELETE, /informes", "POST, /informes/1", "PUT, /informes/1", "DELETE, /informes/1"})
    @DisplayName("Un método no permitido devuelve 405")
    void metodosNoPermitidos(String metodo, String ruta) throws Exception {
        assertEquals(405, pedir(metodo, ruta).statusCode());
    }

    @ParameterizedTest(name = "rol {0}")
    @ValueSource(strings = {"PACIENTE", "PERSONAL_ADMINISTRATIVO", "ADMINISTRADOR", "OTRO"})
    @DisplayName("Sin rol de médico las consultas devuelven 403")
    void sinPermiso(String rol) throws Exception {
        assertAll(
                () -> assertEquals(403, pedir("GET", "/informes?pacienteId=" + ana, rol).statusCode()),
                () -> assertEquals("{\"error\":\"SIN_PERMISO\"}", pedir("GET", "/informes/1", rol).body()));
    }

    @Test
    @DisplayName("Sin cabeceras de usuario se devuelve 403")
    void sinCabeceras() throws Exception {
        assertEquals(403, pedir("GET", "/informes/1", null).statusCode());
    }

    // ---- Lectura del parámetro pacienteId ----

    @ParameterizedTest(name = "consulta \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {"otro=1", "=5", "pacienteId", "pacienteId=x"})
    @DisplayName("Si falta pacienteId o no es un número se lanza IllegalArgumentException")
    void leerPacienteIdNoValido(String consulta) {
        assertThrows(IllegalArgumentException.class, () -> InformesServidorHttp.leerPacienteId(consulta));
    }

    @ParameterizedTest(name = "consulta \"{0}\" -> {1}")
    @CsvSource(delimiter = '|', value = {"pacienteId=7 | 7", "a=b&pacienteId=12 | 12", "pacienteId=%2042 | 42"})
    @DisplayName("Se lee el pacienteId de la consulta, aunque haya otros parámetros o espacios codificados")
    void leerPacienteId(String consulta, long esperado) {
        assertEquals(esperado, InformesServidorHttp.leerPacienteId(consulta));
    }
}
