package permiso;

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
import rol.RolSistema;
import rol.RolesRepositorioMemoria;

/** CU39 - Servidor: rutas HTTP de la gestión de permisos (D-066). */
class PermisosServidorHttpTest {

    private final HttpClient http = HttpClient.newHttpClient();
    private HttpServer servidor;
    private PermisosRepositorioMemoria permisos;
    private long tecnico;
    private long becario;

    @BeforeEach
    void setUp() throws Exception {
        RolesRepositorioMemoria roles = new RolesRepositorioMemoria();
        permisos = new PermisosRepositorioMemoria();
        servidor = PacientesServidorHttp.iniciar(new PacientesServiceImpl(new PacientesRepositorioMemoria()), 0);
        PermisosServidorHttp.registrar(servidor, new PermisosServiceImpl(roles, permisos));

        tecnico = roles.guardar(new RolSistema(0, "Técnico", "Realiza pruebas", true, false, "admin",
                LocalDateTime.now())).id();
        becario = roles.guardar(new RolSistema(0, "Becario", "Rol antiguo", false, false, "admin",
                LocalDateTime.now())).id();
        permisos.guardar(tecnico, List.of("PRUEBAS_REALIZAR"));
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
            peticion.header("X-Usuario", "admin").header("X-Rol", rol);
        }
        return http.send(peticion.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> pedir(String metodo, String ruta, String cuerpo) throws Exception {
        return pedir(metodo, ruta, cuerpo, "ADMINISTRADOR");
    }

    // ---- Consultas ----

    @Test
    @DisplayName("GET /permisos devuelve el catálogo con código, nombre y descripción")
    void catalogo() throws Exception {
        // Ejecutar
        HttpResponse<String> r = pedir("GET", "/permisos", null);
        // Comprobar
        assertAll(
                () -> assertEquals(200, r.statusCode()),
                () -> assertTrue(r.body().startsWith("[{\"codigo\":\"CITAS_PROPIAS_CONSULTAR\","
                        + "\"nombre\":\"Consultar sus propias citas\",\"descripcion\":")),
                () -> assertTrue(r.headers().firstValue("Content-Type").orElse("").startsWith("application/json")),
                () -> assertEquals(200, pedir("GET", "/permisos/", null).statusCode()));
    }

    @Test
    @DisplayName("GET /permisos/roles/{rolId} devuelve los códigos del rol, básico o personalizado")
    void permisosDeRol() throws Exception {
        assertAll(
                () -> assertEquals("[\"SOLICITUDES_PRESCRIBIR\",\"PRUEBAS_REALIZAR\",\"INFORMES_CREAR\","
                        + "\"INFORMES_CONSULTAR\"]", pedir("GET", "/permisos/roles/2", null).body()),
                () -> assertEquals("[\"PRUEBAS_REALIZAR\"]", pedir("GET", "/permisos/roles/" + tecnico, null).body()),
                () -> assertEquals("[]", pedir("GET", "/permisos/roles/" + becario, null).body()));
    }

    // ---- Asignar e historial ----

    @Test
    @DisplayName("PUT /permisos/roles/{rolId} sustituye los permisos y el historial lo recoge")
    void asignarYHistorial() throws Exception {
        // Ejecutar
        HttpResponse<String> asignado = pedir("PUT", "/permisos/roles/" + tecnico,
                "{\"permisos\":[\"INFORMES_CONSULTAR\",\"PRUEBAS_REALIZAR\",\"INFORMES_CONSULTAR\"]}");
        HttpResponse<String> historial = pedir("GET", "/permisos/roles/" + tecnico + "/historial", null);
        // Comprobar
        assertAll(
                () -> assertEquals(200, asignado.statusCode()),
                () -> assertEquals("[\"PRUEBAS_REALIZAR\",\"INFORMES_CONSULTAR\"]", asignado.body()),
                () -> assertEquals(List.of("PRUEBAS_REALIZAR", "INFORMES_CONSULTAR"), permisos.permisosDe(tecnico)),
                () -> assertEquals(200, historial.statusCode()),
                () -> assertTrue(historial.body().contains("\"permisosAnteriores\":[\"PRUEBAS_REALIZAR\"]")),
                () -> assertTrue(historial.body().contains("\"realizadoPor\":\"admin\"")),
                () -> assertTrue(historial.body().contains("\"fechaCambio\":\"")));
    }

    @Test
    @DisplayName("Una lista vacía retira todos los permisos")
    void listaVacia() throws Exception {
        // Ejecutar
        HttpResponse<String> r = pedir("PUT", "/permisos/roles/" + tecnico, "{\"permisos\":[]}");
        // Comprobar
        assertAll(
                () -> assertEquals(200, r.statusCode()),
                () -> assertEquals("[]", r.body()));
    }

    // ---- Errores ----

    @ParameterizedTest(name = "cuerpo: {0}")
    @ValueSource(strings = {
        "",
        "{roto",
        "{}",
        "{\"permisos\":null}",
        "{\"permisos\":[null]}",
        "{\"permisos\":[\"VOLAR\"]}",
        "{\"permisos\":[\"PRUEBAS_REALIZAR\"]}",
        "{\"permisos\":\"PRUEBAS_REALIZAR\"}"})
    @DisplayName("Un cuerpo no válido, un permiso que no existe o sin cambios devuelve 400 y no cambia nada")
    void cuerpoNoValido(String cuerpo) throws Exception {
        // Ejecutar
        HttpResponse<String> r = pedir("PUT", "/permisos/roles/" + tecnico, cuerpo);
        // Comprobar
        assertAll(
                () -> assertEquals(400, r.statusCode()),
                () -> assertEquals("{\"error\":\"DATOS_INVALIDOS\"}", r.body()),
                () -> assertEquals(List.of("PRUEBAS_REALIZAR"), permisos.permisosDe(tecnico)));
    }

    @Test
    @DisplayName("Modificar un rol básico o inactivo devuelve 409")
    void rolNoModificable() throws Exception {
        assertAll(
                () -> assertEquals("{\"error\":\"ROL_NO_MODIFICABLE\"}",
                        pedir("PUT", "/permisos/roles/2", "{\"permisos\":[]}").body()),
                () -> assertEquals(409, pedir("PUT", "/permisos/roles/" + becario, "{\"permisos\":[]}").statusCode()));
    }

    @ParameterizedTest(name = "{0} {1} -> {2}")
    @CsvSource({
        "GET,    /permisos/roles/99,           404",
        "PUT,    /permisos/roles/99,           404",
        "GET,    /permisos/roles/99/historial, 404",
        "GET,    /permisos/roles/abc,          400",
        "GET,    /permisos/roles/0,            400",
        "GET,    /permisos/roles/-1,           400",
        "GET,    /permisos/roles/0/historial,  400",
        "GET,    /permisos/roles/,             400",
        "POST,   /permisos,                    405",
        "DELETE, /permisos/roles/2,            405",
        "POST,   /permisos/roles/2,            405",
        "PUT,    /permisos/roles/2/historial,  405",
        "GET,    /permisosx,                   404"
    })
    @DisplayName("Un rol inexistente devuelve 404, un id no válido 400 y un método no permitido 405")
    void rutasYMetodos(String metodo, String ruta, int esperado) throws Exception {
        assertEquals(esperado, pedir(metodo, ruta, metodo.equals("PUT") ? "{\"permisos\":[]}" : null).statusCode());
    }

    // ---- Permisos ----

    @ParameterizedTest(name = "rol {0}")
    @ValueSource(strings = {"PACIENTE", "MEDICO", "PERSONAL_ADMINISTRATIVO", "OTRO"})
    @DisplayName("Sin rol de administrador todas las rutas devuelven 403 y no cambia nada")
    void sinPermiso(String rol) throws Exception {
        assertAll(
                () -> assertEquals(403, pedir("GET", "/permisos", null, rol).statusCode()),
                () -> assertEquals(403, pedir("GET", "/permisos/roles/2", null, rol).statusCode()),
                () -> assertEquals("{\"error\":\"SIN_PERMISO\"}",
                        pedir("PUT", "/permisos/roles/" + tecnico, "{\"permisos\":[]}", rol).body()),
                () -> assertEquals(403, pedir("GET", "/permisos/roles/2/historial", null, rol).statusCode()),
                () -> assertEquals(List.of("PRUEBAS_REALIZAR"), permisos.permisosDe(tecnico)));
    }

    @Test
    @DisplayName("Sin cabeceras de usuario se devuelve 403")
    void sinCabeceras() throws Exception {
        assertEquals(403, pedir("GET", "/permisos", null, null).statusCode());
    }

    @Test
    @DisplayName("Un error inesperado del servicio devuelve 500")
    void errorInterno() throws Exception {
        // Preparar: un servicio que falla de forma inesperada en otro servidor
        HttpServer otro = PacientesServidorHttp.iniciar(new PacientesServiceImpl(new PacientesRepositorioMemoria()), 0);
        PermisosServidorHttp.registrar(otro, new PermisosService() {
            @Override
            public List<Permiso> consultarCatalogo(Usuario solicitante) {
                throw new IllegalStateException("Fallo inesperado");
            }

            @Override
            public List<String> consultarPermisosDeRol(Usuario solicitante, long rolId) {
                throw new IllegalStateException("Fallo inesperado");
            }

            @Override
            public List<String> asignarPermisos(Usuario solicitante, long rolId, DatosPermisos datos) {
                throw new IllegalStateException("Fallo inesperado");
            }

            @Override
            public List<CambioPermisos> consultarHistorial(Usuario solicitante, long rolId) {
                throw new IllegalStateException("Fallo inesperado");
            }
        });
        try {
            // Ejecutar
            HttpResponse<String> r = http.send(HttpRequest.newBuilder(URI.create(
                    "http://localhost:" + otro.getAddress().getPort() + "/permisos"))
                    .header("X-Usuario", "admin").header("X-Rol", "ADMINISTRADOR").build(),
                    HttpResponse.BodyHandlers.ofString());
            // Comprobar
            assertAll(
                    () -> assertEquals(500, r.statusCode()),
                    () -> assertEquals("{\"error\":\"ERROR_INTERNO\"}", r.body()));
        } finally {
            otro.stop(0);
        }
    }

    // ---- Lectura del id ----

    @ParameterizedTest(name = "\"{0}\" -> {1}")
    @CsvSource({"1, 1", "' 7 ', 7", "9223372036854775807, 9223372036854775807"})
    @DisplayName("Se lee un id positivo, quitando espacios (valor límite 1 y máximo long)")
    void leerId(String texto, long esperado) {
        assertEquals(esperado, PermisosServidorHttp.leerId(texto));
    }

    @Test
    @DisplayName("Registrar las rutas exige un servidor y un servicio")
    void registrarObligatorios() {
        assertAll(
                () -> assertThrows(IllegalArgumentException.class, () -> PermisosServidorHttp.registrar(null, null)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> PermisosServidorHttp.registrar(servidor, null)));
    }
}
