package integracion;

import static org.junit.jupiter.api.Assertions.*;

import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;

import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

class IdentidadSsoTest {

    private static final String IDENTIDAD = "{\"usuario\":\"ana\",\"rol\":\"MEDICO\"}";

    private final Usuario medico = new Usuario("ana", Rol.MEDICO);
    private final AtomicInteger estadoSso = new AtomicInteger(200);
    private final AtomicReference<String> cuerpoSso = new AtomicReference<>(IDENTIDAD);
    private final AtomicReference<String> autorizacion = new AtomicReference<>();

    private SistemasHospitalariosRepositorioMemoria sistemas;
    private IdentidadSsoService servicio;
    private HttpServer sso;
    private HttpServer servidor;
    private String urlSso;

    @BeforeEach
    void preparar() throws Exception {
        sso = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        sso.createContext("/identidad", exchange -> {
            autorizacion.set(exchange.getRequestHeaders().getFirst("Authorization"));
            byte[] bytes = cuerpoSso.get().getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(estadoSso.get(), bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        sso.start();
        urlSso = "http://127.0.0.1:" + sso.getAddress().getPort() + "/";

        sistemas = new SistemasHospitalariosRepositorioMemoria();
        servicio = new IdentidadSsoService(sistemas, new SsoClienteHttp());

        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        IdentidadSsoServidorHttp.registrar(servidor, servicio);
        servidor.start();
    }

    @AfterEach
    void parar() {
        sso.stop(0);
        servidor.stop(0);
    }

    private long configurar(String tipo, String url, boolean activo) {
        return sistemas.guardar(new SistemaHospitalario(0, "Sistema", tipo, url, activo)).id();
    }

    private int estadoDe(Usuario usuario, String token) {
        return assertThrows(SsoException.class,
                () -> servicio.validar(usuario, token)).getEstado();
    }

    @Test
    void validaLaIdentidadDelPrimerSsoActivo() throws Exception {
        configurar("RIS", "http://127.0.0.1:1", true);
        configurar("SSO", "http://127.0.0.1:1", false);
        long id = configurar("sso", urlSso, true);
        configurar("SSO", "http://127.0.0.1:1", true);

        assertEquals(new IdentidadValidada("ana", Rol.MEDICO, id),
                servicio.validar(medico, "abc.123"));
        assertEquals("Bearer abc.123", autorizacion.get());
    }

    @Test
    void exigeUsuarioYToken() {
        configurar("SSO", urlSso, true);

        assertThrows(SinPermisoException.class, () -> servicio.validar(null, "abc"));
        assertEquals(400, estadoDe(medico, null));
        assertEquals(400, estadoDe(medico, ""));
        assertEquals(400, estadoDe(medico, "abc\r\nX-Otra: 1"));
        assertNull(autorizacion.get());
    }

    @Test
    void rechazaUnaIdentidadQueNoCoincide() {
        configurar("SSO", urlSso, true);

        assertThrows(SinPermisoException.class,
                () -> servicio.validar(new Usuario("luis", Rol.MEDICO), "abc"));
        assertThrows(SinPermisoException.class,
                () -> servicio.validar(new Usuario("ana", Rol.ADMINISTRADOR), "abc"));
    }

    @Test
    void sinSsoUtilizableDevuelve503() {
        configurar("SSO", urlSso, false);
        assertEquals(503, estadoDe(medico, "abc"));

        configurar("SSO", "https://sso.example.org", true);
        assertEquals(503, estadoDe(medico, "abc"));
        assertNull(autorizacion.get());
    }

    @Test
    void distingueTokenRechazadoDeRespuestaNoValida() {
        configurar("SSO", urlSso, true);

        for (int estado : new int[] {401, 403}) {
            estadoSso.set(estado);
            assertEquals(401, estadoDe(medico, "abc"));
        }

        estadoSso.set(500);
        assertEquals(502, estadoDe(medico, "abc"));

        estadoSso.set(200);
        for (String cuerpo : new String[] {"", "no es json", "{}",
                "{\"usuario\":\"ana\"}", " ".repeat(5000)}) {
            cuerpoSso.set(cuerpo);
            assertEquals(502, estadoDe(medico, "abc"), cuerpo.trim());
        }

        sso.stop(0);
        assertEquals(502, estadoDe(medico, "abc"));
    }

    private HttpResponse<String> pedir(String ruta, String metodo,
            String rol, String autorizacionCabecera) throws Exception {
        var peticion = HttpRequest.newBuilder(URI.create(
                "http://127.0.0.1:" + servidor.getAddress().getPort() + ruta))
                .method(metodo, HttpRequest.BodyPublishers.noBody())
                .header("X-Usuario", "ana")
                .header("X-Rol", rol);
        if (autorizacionCabecera != null) {
            peticion.header("Authorization", autorizacionCabecera);
        }
        return HttpClient.newHttpClient().send(peticion.build(),
                HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void rutaHttp() throws Exception {
        configurar("SSO", urlSso, true);

        var correcta = pedir("/sso/validar", "POST", "MEDICO", "Bearer abc");
        assertEquals(200, correcta.statusCode());
        assertTrue(correcta.body().contains("\"usuario\":\"ana\""));
        assertFalse(correcta.body().contains("abc"));

        assertEquals(400, pedir("/sso/validar", "POST", "MEDICO", null).statusCode());
        assertEquals(400, pedir("/sso/validar", "POST", "MEDICO", "Basic abc").statusCode());
        assertEquals(403, pedir("/sso/validar", "POST", "PACIENTE", "Bearer abc").statusCode());
        assertEquals(403, pedir("/sso/validar", "POST", "OTRO", "Bearer abc").statusCode());
        assertEquals(405, pedir("/sso/validar", "GET", "MEDICO", "Bearer abc").statusCode());
        assertEquals(404, pedir("/sso/otra", "POST", "MEDICO", "Bearer abc").statusCode());

        estadoSso.set(401);
        assertEquals(401, pedir("/sso/validar", "POST", "MEDICO", "Bearer abc").statusCode());
    }
}
