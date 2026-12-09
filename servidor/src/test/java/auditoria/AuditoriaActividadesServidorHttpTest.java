package auditoria;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import paciente.PacientesRepositorioMemoria;
import paciente.PacientesServiceImpl;
import paciente.PacientesServidorHttp;
import paciente.Usuario;

/**
 * CU40 - Servidor: registro automático de las actividades en todas las rutas y ruta de consulta
 * GET /auditoria/actividades (D-067).
 * Una ruta de prueba /roles responde 201, 200, 204, 400 o 403 según el método y el rol.
 */
class AuditoriaActividadesServidorHttpTest {

    private final HttpClient http = HttpClient.newHttpClient();
    private ActividadesRepositorioMemoria repositorio;
    private HttpServer servidor;

    @BeforeEach
    void setUp() throws IOException {
        repositorio = new ActividadesRepositorioMemoria();
        AuditoriaActividadesServiceImpl servicio = new AuditoriaActividadesServiceImpl(repositorio);
        servidor = new ServidorHttpAuditable(
                HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0), null, servicio);
        servidor.createContext("/roles", AuditoriaActividadesServidorHttpTest::rutaDePrueba);
        AuditoriaActividadesServidorHttp.registrar(servidor, servicio);
        servidor.start();
    }

    @AfterEach
    void tearDown() {
        servidor.stop(0);
    }

    //Ruta de prueba: solo el administrador modifica; un nombre vacío da 400
    private static void rutaDePrueba(HttpExchange exchange) throws IOException {
        String cuerpo = new String(exchange.getRequestBody().readAllBytes());
        int codigo;
        if (!"ADMINISTRADOR".equals(exchange.getRequestHeaders().getFirst("X-Rol"))) {
            codigo = 403;
        } else if (cuerpo.contains("\"nombre\":\"\"")) {
            codigo = 400;
        } else {
            codigo = switch (exchange.getRequestMethod()) {
                case "POST" -> 201;
                case "DELETE" -> 204;
                default -> 200;
            };
        }
        exchange.sendResponseHeaders(codigo, codigo == 204 ? -1 : 0);
        exchange.close();
    }

    private HttpResponse<String> pedir(String metodo, String ruta, String cuerpo, String usuario, String rol)
            throws Exception {
        HttpRequest.Builder peticion = HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:" + servidor.getAddress().getPort() + ruta))
                .method(metodo, cuerpo == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(cuerpo));
        if (rol != null) {
            peticion.header("X-Usuario", usuario).header("X-Rol", rol);
        }
        return http.send(peticion.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> consultar(String parametros) throws Exception {
        return pedir("GET", "/auditoria/actividades" + parametros, null, "admin", "ADMINISTRADOR");
    }

    //El filtro registra la actividad después de enviar la respuesta: se espera a que aparezca
    private void esperarActividades(int numero) throws InterruptedException {
        long limite = System.currentTimeMillis() + 3000;
        while (repositorio.todas().size() < numero && System.currentTimeMillis() < limite) {
            Thread.sleep(10);
        }
        assertEquals(numero, repositorio.todas().size());
    }

    // ---- Registro automático ----

    @Test
    @DisplayName("Las altas, modificaciones y bajas correctas se registran solas con su operación y recurso")
    void registraModificaciones() throws Exception {
        // Ejecutar
        pedir("POST", "/roles", "{\"nombre\":\"Técnico\"}", "admin", "ADMINISTRADOR");
        pedir("PUT", "/roles/5", "{\"nombre\":\"Técnico 2\"}", "admin", "ADMINISTRADOR");
        pedir("DELETE", "/roles/5", null, "admin", "ADMINISTRADOR");
        esperarActividades(3);
        // Comprobar
        List<ActividadUsuario> todas = repositorio.todas();
        assertAll(
                () -> assertEquals(List.of(OperacionActividad.ALTA, OperacionActividad.MODIFICACION,
                        OperacionActividad.BAJA), todas.stream().map(ActividadUsuario::operacion).toList()),
                () -> assertTrue(todas.stream().allMatch(a -> a.resultado() == ResultadoActividad.CORRECTA)),
                () -> assertTrue(todas.stream().allMatch(a -> a.recurso().equals("/roles"))),
                () -> assertNull(todas.get(0).recursoId()),
                () -> assertEquals(5L, todas.get(1).recursoId()),
                () -> assertEquals("admin", todas.get(2).usuario()));
    }

    @Test
    @DisplayName("Un intento sin permiso se registra como denegado, con el usuario y el rol de las cabeceras")
    void registraDenegada() throws Exception {
        // Ejecutar
        HttpResponse<String> r = pedir("DELETE", "/roles/5", null, "dr.lopez", "MEDICO");
        esperarActividades(1);
        // Comprobar
        ActividadUsuario actividad = repositorio.todas().get(0);
        assertAll(
                () -> assertEquals(403, r.statusCode()),
                () -> assertEquals(ResultadoActividad.DENEGADA, actividad.resultado()),
                () -> assertEquals("dr.lopez", actividad.usuario()),
                () -> assertEquals("MEDICO", actividad.rol()));
    }

    @Test
    @DisplayName("Las consultas y las peticiones con otros errores no se registran")
    void noRegistraConsultasNiErrores() throws Exception {
        // Ejecutar: una consulta, un 400, una consulta del propio registro y, al final, un alta que sí cuenta
        pedir("GET", "/roles", null, "admin", "ADMINISTRADOR");
        pedir("POST", "/roles", "{\"nombre\":\"\"}", "admin", "ADMINISTRADOR");
        consultar("");
        pedir("POST", "/roles", "{\"nombre\":\"Becario\"}", "admin", "ADMINISTRADOR");
        esperarActividades(1);
        // Comprobar: solo está el último alta
        assertEquals(OperacionActividad.ALTA, repositorio.todas().get(0).operacion());
    }

    // ---- Consulta GET /auditoria/actividades ----

    @Test
    @DisplayName("GET /auditoria/actividades devuelve las actividades en JSON, de la más reciente a la más antigua")
    void consultarActividades() throws Exception {
        // Preparar
        pedir("POST", "/roles", "{\"nombre\":\"Técnico\"}", "admin", "ADMINISTRADOR");
        esperarActividades(1);
        pedir("DELETE", "/roles/5", null, "dr.lopez", "MEDICO");
        esperarActividades(2);
        // Ejecutar
        HttpResponse<String> r = consultar("");
        // Comprobar
        assertAll(
                () -> assertEquals(200, r.statusCode()),
                () -> assertTrue(r.body().startsWith("[{\"id\":2,\"usuario\":\"dr.lopez\",\"rol\":\"MEDICO\",\"fechaHora\":\"")),
                () -> assertTrue(r.body().contains("\"operacion\":\"BAJA\",\"recurso\":\"/roles\",\"recursoId\":5,"
                        + "\"resultado\":\"DENEGADA\"")),
                () -> assertTrue(r.body().contains("\"id\":1,\"usuario\":\"admin\"")),
                () -> assertTrue(r.headers().firstValue("Content-Type").orElse("").startsWith("application/json")));
    }

    @Test
    @DisplayName("Los filtros de la URL se aplican, también codificados y con la barra final")
    void consultarConFiltros() throws Exception {
        // Preparar
        pedir("POST", "/roles", "{\"nombre\":\"Técnico\"}", "admin", "ADMINISTRADOR");
        pedir("DELETE", "/roles/5", null, "dr.lopez", "MEDICO");
        esperarActividades(2);
        String hoy = LocalDate.now().toString();
        // Ejecutar y comprobar
        assertAll(
                () -> assertTrue(consultar("?usuario=DR.LOPEZ").body().contains("\"usuario\":\"dr.lopez\"")),
                () -> assertFalse(consultar("?usuario=dr.lopez").body().contains("\"usuario\":\"admin\"")),
                () -> assertEquals("[]", consultar("?recurso=%2Fpacientes").body()),
                () -> assertTrue(consultar("?recurso=%2Froles&desde=" + hoy + "&hasta=" + hoy).body().contains("\"id\":2")),
                () -> assertEquals("[]", consultar("?desde=" + LocalDate.now().plusDays(1)).body()),
                () -> assertEquals(200, pedir("GET", "/auditoria/actividades/", null, "admin", "ADMINISTRADOR")
                        .statusCode()));
    }

    @ParameterizedTest(name = "consulta \"{0}\" -> 400")
    @ValueSource(strings = {"?desde=09-12-2026", "?hasta=ayer", "?desde=2026-02-30", "?desde=2026-12-10&hasta=2026-12-09"})
    @DisplayName("Una fecha mal escrita o desde posterior a hasta devuelve 400")
    void fechasNoValidas(String parametros) throws Exception {
        // Ejecutar
        HttpResponse<String> r = consultar(parametros);
        // Comprobar
        assertAll(
                () -> assertEquals(400, r.statusCode()),
                () -> assertEquals("{\"error\":\"DATOS_INVALIDOS\"}", r.body()));
    }

    @ParameterizedTest(name = "{0} {1} -> {2}")
    @CsvSource({
        "POST,   /auditoria/actividades,   405",
        "DELETE, /auditoria/actividades,   405",
        "GET,    /auditoria/actividades/1, 404",
        "GET,    /auditoria/actividadesx,  404"
    })
    @DisplayName("Un método no permitido devuelve 405 y una ruta desconocida 404")
    void metodosYRutas(String metodo, String ruta, int esperado) throws Exception {
        assertEquals(esperado, pedir(metodo, ruta, null, "admin", "ADMINISTRADOR").statusCode());
    }

    @ParameterizedTest(name = "rol {0}")
    @ValueSource(strings = {"PACIENTE", "MEDICO", "PERSONAL_ADMINISTRATIVO", "OTRO"})
    @DisplayName("Sin rol de administrador la consulta devuelve 403")
    void sinPermiso(String rol) throws Exception {
        // Ejecutar
        HttpResponse<String> r = pedir("GET", "/auditoria/actividades", null, "otro", rol);
        // Comprobar
        assertAll(
                () -> assertEquals(403, r.statusCode()),
                () -> assertEquals("{\"error\":\"SIN_PERMISO\"}", r.body()));
    }

    @Test
    @DisplayName("Sin cabeceras de usuario la consulta devuelve 403")
    void sinCabeceras() throws Exception {
        assertEquals(403, pedir("GET", "/auditoria/actividades", null, null, null).statusCode());
    }

    // ---- Errores internos y lectura de filtros ----

    @Test
    @DisplayName("Un error inesperado del servicio devuelve 500 y un fallo al auditar no cambia la respuesta")
    void erroresInternos() throws Exception {
        // Preparar: un servicio que falla siempre, en otro servidor
        AuditoriaActividadesService roto = new AuditoriaActividadesService() {
            @Override
            public Optional<ActividadUsuario> registrar(String usuario, String rol, String metodo, String ruta,
                    int codigo) {
                throw new IllegalStateException("Fallo inesperado");
            }

            @Override
            public List<ActividadUsuario> consultar(Usuario solicitante, FiltroActividades filtro) {
                throw new IllegalStateException("Fallo inesperado");
            }
        };
        HttpServer otro = new ServidorHttpAuditable(HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0),
                null, roto);
        otro.createContext("/roles", AuditoriaActividadesServidorHttpTest::rutaDePrueba);
        AuditoriaActividadesServidorHttp.registrar(otro, roto);
        otro.start();
        try {
            String base = "http://127.0.0.1:" + otro.getAddress().getPort();
            // Ejecutar
            HttpResponse<String> alta = http.send(HttpRequest.newBuilder(URI.create(base + "/roles"))
                    .header("X-Usuario", "admin").header("X-Rol", "ADMINISTRADOR")
                    .POST(HttpRequest.BodyPublishers.ofString("{\"nombre\":\"T\"}")).build(),
                    HttpResponse.BodyHandlers.ofString());
            HttpResponse<String> consulta = http.send(HttpRequest.newBuilder(URI.create(base + "/auditoria/actividades"))
                    .header("X-Usuario", "admin").header("X-Rol", "ADMINISTRADOR").build(),
                    HttpResponse.BodyHandlers.ofString());
            // Comprobar
            assertAll(
                    () -> assertEquals(201, alta.statusCode()),
                    () -> assertEquals(500, consulta.statusCode()),
                    () -> assertEquals("{\"error\":\"ERROR_INTERNO\"}", consulta.body()));
        } finally {
            otro.stop(0);
        }
    }

    @Test
    @DisplayName("Los filtros se leen de la consulta; los vacíos, mal formados o desconocidos se ignoran")
    void leerFiltro() {
        assertAll(
                () -> assertEquals(FiltroActividades.sinFiltros(), AuditoriaActividadesServidorHttp.leerFiltro(null)),
                () -> assertEquals(FiltroActividades.sinFiltros(),
                        AuditoriaActividadesServidorHttp.leerFiltro("usuario=&=x&sinIgual&otro=1")),
                () -> assertEquals(new FiltroActividades("lucía g", "/roles", LocalDate.of(2026, 12, 1),
                        LocalDate.of(2026, 12, 9)), AuditoriaActividadesServidorHttp.leerFiltro(
                        "usuario=luc%C3%ADa+g&recurso=%2Froles&desde=2026-12-01&hasta=2026-12-09")));
    }

    // ---- Construcción del servidor auditable ----

    @Test
    @DisplayName("El servidor auditable exige un servidor y al menos una de las dos auditorías")
    void servidorAuditableObligatorios() throws IOException {
        HttpServer base = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        assertAll(
                () -> assertThrows(IllegalArgumentException.class,
                        () -> new ServidorHttpAuditable(null, null, new AuditoriaActividadesServiceImpl(repositorio))),
                () -> assertThrows(IllegalArgumentException.class, () -> new ServidorHttpAuditable(base, null, null)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> AuditoriaActividadesServidorHttp.registrar(null, null)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> AuditoriaActividadesServidorHttp.registrar(servidor, null)));
    }

    @Test
    @DisplayName("Al arrancar con la auditoría de actividades el servidor de pacientes es auditable")
    void iniciarConActividades() throws IOException {
        // Ejecutar
        HttpServer conActividades = PacientesServidorHttp.iniciar(
                new PacientesServiceImpl(new PacientesRepositorioMemoria()), 0, null,
                new AuditoriaActividadesServiceImpl(repositorio));
        HttpServer sinAuditoria = PacientesServidorHttp.iniciar(
                new PacientesServiceImpl(new PacientesRepositorioMemoria()), 0, null, null);
        try {
            // Comprobar
            assertAll(
                    () -> assertInstanceOf(ServidorHttpAuditable.class, conActividades),
                    () -> assertFalse(sinAuditoria instanceof ServidorHttpAuditable));
        } finally {
            conActividades.stop(0);
            sinAuditoria.stop(0);
        }
    }
}
