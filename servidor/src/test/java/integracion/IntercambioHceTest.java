package integracion;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;

import informe.InformePrueba;
import informe.InformesRepositorioMemoria;
import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

class IntercambioHceTest {

    private HttpServer servidor;
    private HttpServer hce;
    private SistemasHospitalariosRepositorioMemoria sistemas;
    private InformesRepositorioMemoria informes;
    private IntercambioHceService servicio;
    private AtomicReference<String> respuestaHce;
    private AtomicReference<String> informeEnviado;
    private AtomicReference<String> rutaHce;
    private AtomicReference<String> metodoHce;
    private AtomicInteger estadoHce;
    private String urlHce;

    private final Usuario admin =
            new Usuario("admin", Rol.ADMINISTRADOR);
    private final Usuario medico =
            new Usuario("medico", Rol.MEDICO);

    @BeforeEach
    void preparar() throws Exception {
        sistemas = new SistemasHospitalariosRepositorioMemoria();
        informes = new InformesRepositorioMemoria();
        informes.guardar(informe(1, 7));

        respuestaHce = new AtomicReference<>(
                "[" + informeJson(2, 7) + "]");
        informeEnviado = new AtomicReference<>();
        rutaHce = new AtomicReference<>();
        metodoHce = new AtomicReference<>();
        estadoHce = new AtomicInteger(200);

        hce = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0);
        hce.createContext("/", exchange -> {
            try {
                rutaHce.set(exchange.getRequestURI().getPath());
                metodoHce.set(exchange.getRequestMethod());
                if (estadoHce.get() != 200) {
                    responder(exchange, estadoHce.get(), "");
                    return;
                }

                if ("PUT".equals(exchange.getRequestMethod())) {
                    informeEnviado.set(new String(
                            exchange.getRequestBody().readAllBytes(),
                            StandardCharsets.UTF_8));
                    responder(exchange, 204, "");
                } else {
                    responder(exchange, 200, respuestaHce.get());
                }
            } finally {
                exchange.close();
            }
        });
        hce.start();

        urlHce = "http://127.0.0.1:" + hce.getAddress().getPort();
        sistemas.guardar(new SistemaHospitalario(
                1, "HCE de prueba", "HCE", urlHce, true));

        servicio = new IntercambioHceService(
                sistemas, informes, new HceClienteHttp());

        servidor = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0);
        IntercambioHceServidorHttp.registrar(servidor, servicio);
        servidor.start();
    }

    @AfterEach
    void cerrar() {
        if (servidor != null) {
            servidor.stop(0);
        }
        if (hce != null) {
            hce.stop(0);
        }
    }

    @Test
    void enviaInformeExistenteALaHce() throws Exception {
        IntercambioHceService.Resultado resultado =
                servicio.enviar(admin, 1);

        assertEquals("ENVIO", resultado.operacion());
        assertEquals(1, resultado.informeId());
        assertEquals("PUT", metodoHce.get());
        assertEquals("/informes/1", rutaHce.get());
        assertTrue(informeEnviado.get().contains("\"pacienteId\":7"));
        assertTrue(informeEnviado.get().contains("\"hallazgos\":\"hallazgos\""));
        assertTrue(informeEnviado.get().contains(
                "\"fechaCreacion\":\"2026-12-10T12:00\""));
    }

    @Test
    void consultaInformesRemotosSinGuardarlosLocalmente() throws Exception {
        List<InformePrueba> resultado =
                servicio.consultarInformes(admin, 7);

        assertEquals("GET", metodoHce.get());
        assertEquals("/pacientes/7/informes", rutaHce.get());
        assertEquals(1, resultado.size());
        assertEquals(2, resultado.get(0).id());
        assertEquals(7, resultado.get(0).pacienteId());
        assertEquals(1, informes.listarPorPaciente(7).size());
    }

    @Test
    void exigeAdministrador() {
        assertThrows(SinPermisoException.class,
                () -> servicio.enviar(medico, 1));
        assertThrows(SinPermisoException.class,
                () -> servicio.consultarInformes(medico, 7));
        assertThrows(SinPermisoException.class,
                () -> servicio.consultarInformes(null, 7));
    }

    @Test
    void validaIdsEInformeLocal() {
        assertEquals(400, assertThrows(HceException.class,
                () -> servicio.enviar(admin, 0)).getEstado());
        assertEquals(404, assertThrows(HceException.class,
                () -> servicio.enviar(admin, 99)).getEstado());
        assertEquals(400, assertThrows(HceException.class,
                () -> servicio.consultarInformes(admin, 0)).getEstado());
    }

    @Test
    void exigeUnaHceActivaConfigurada() {
        sistemas = new SistemasHospitalariosRepositorioMemoria();
        servicio = new IntercambioHceService(
                sistemas, informes, new HceClienteHttp());

        assertEquals(503, assertThrows(HceException.class,
                () -> servicio.enviar(admin, 1)).getEstado());

        sistemas.guardar(new SistemaHospitalario(
                1, "HCE inactiva", "HCE", urlHce, false));
        assertEquals(503, assertThrows(HceException.class,
                () -> servicio.consultarInformes(admin, 7)).getEstado());
    }

    @Test
    void ignoraSistemasDeOtroTipoYSeleccionaLaHceActiva() throws Exception {
        sistemas.guardar(new SistemaHospitalario(
                2, "RIS", "RIS", urlHce, true));
        sistemas.guardar(new SistemaHospitalario(
                3, "HCE inactiva", "HCE", urlHce, false));

        assertEquals("ENVIO", servicio.enviar(admin, 1).operacion());
        assertEquals("/informes/1", rutaHce.get());
    }

    @Test
    void rechazaDestinoQueNoSeaLoopback() {
        sistemas.guardar(new SistemaHospitalario(
                1, "HCE externa", "HCE",
                "https://hce.example.org", true));

        assertEquals(400, assertThrows(HceException.class,
                () -> servicio.enviar(admin, 1)).getEstado());
    }

    @Test
    void rechazaInformeRemotoDeOtroPaciente() {
        respuestaHce.set("[" + informeJson(2, 99) + "]");

        assertEquals(502, assertThrows(HceException.class,
                () -> servicio.consultarInformes(admin, 7)).getEstado());
    }

    @Test
    void rechazaRespuestaRemotaInvalida() {
        respuestaHce.set("{");
        assertEquals(502, assertThrows(HceException.class,
                () -> servicio.consultarInformes(admin, 7)).getEstado());

        respuestaHce.set("null");
        assertEquals(502, assertThrows(HceException.class,
                () -> servicio.consultarInformes(admin, 7)).getEstado());

        respuestaHce.set("[null]");
        assertEquals(502, assertThrows(HceException.class,
                () -> servicio.consultarInformes(admin, 7)).getEstado());
    }

    @Test
    void rechazaFechasRemotasInvalidas() {
        respuestaHce.set("[" + informeJson(2, 7)
                .replace("2026-12-10T12:00:00", "fecha-invalida") + "]");
        assertEquals(502, assertThrows(HceException.class,
                () -> servicio.consultarInformes(admin, 7)).getEstado());

        respuestaHce.set("[" + informeJson(2, 7)
                .replace("\"2026-12-10T12:00:00\"", "{}") + "]");
        assertEquals(502, assertThrows(HceException.class,
                () -> servicio.consultarInformes(admin, 7)).getEstado());
    }

    @Test
    void gestionaErroresDeLaHce() {
        estadoHce.set(500);

        assertEquals(502, assertThrows(HceException.class,
                () -> servicio.enviar(admin, 1)).getEstado());
        assertEquals(502, assertThrows(HceException.class,
                () -> servicio.consultarInformes(admin, 7)).getEstado());
    }

    @Test
    void gestionaHceNoDisponible() {
        hce.stop(0);
        hce = null;

        assertEquals(502, assertThrows(HceException.class,
                () -> servicio.consultarInformes(admin, 7)).getEstado());
    }

    @Test
    void rutasHttpAtiendenEnvioYConsulta() throws Exception {
        var envio = pedir("/hce/informes/1/enviar", "POST", "ADMINISTRADOR");
        assertEquals(200, envio.statusCode());
        assertTrue(envio.body().contains("ENVIO"));

        var consulta = pedir(
                "/hce/pacientes/7/informes", "GET", "ADMINISTRADOR");
        assertEquals(200, consulta.statusCode());
        assertTrue(consulta.body().contains("\"id\":2"));
    }

    @Test
    void rutasHttpGestionanPermisosIdsMetodosYRutas() throws Exception {
        assertEquals(403, pedir(
                "/hce/informes/1/enviar", "POST", "MEDICO").statusCode());
        assertEquals(403, pedir(
                "/hce/pacientes/7/informes", "GET", null).statusCode());
        assertEquals(400, pedir(
                "/hce/informes/no-id/enviar", "POST",
                "ADMINISTRADOR").statusCode());
        assertEquals(400, pedir(
                "/hce/pacientes/0/informes", "GET",
                "ADMINISTRADOR").statusCode());
        assertEquals(404, pedir(
                "/hce/desconocido", "GET",
                "ADMINISTRADOR").statusCode());
        assertEquals(405, pedir(
                "/hce/informes/1/enviar", "GET",
                "ADMINISTRADOR").statusCode());
    }

    @Test
    void rutaHttpDevuelveErrorRemotoComo502() throws Exception {
        estadoHce.set(500);
        assertEquals(502, pedir(
                "/hce/informes/1/enviar", "POST",
                "ADMINISTRADOR").statusCode());
    }

    private HttpResponse<String> pedir(
            String ruta, String metodo, String rol) throws Exception {
        HttpRequest.Builder peticion = HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:"
                        + servidor.getAddress().getPort() + ruta))
                .timeout(Duration.ofSeconds(15))
                .header("X-Usuario", "usuario-prueba");
        if (rol != null) {
            peticion.header("X-Rol", rol);
        }
        peticion.method(metodo, HttpRequest.BodyPublishers.noBody());
        return HttpClient.newHttpClient().send(
                peticion.build(), HttpResponse.BodyHandlers.ofString());
    }

    private static InformePrueba informe(long id, long pacienteId) {
        return new InformePrueba(
                id,
                id + 10,
                pacienteId,
                3,
                "hallazgos",
                "conclusion",
                null,
                "medico",
                LocalDateTime.parse("2026-12-10T12:00:00"));
    }

    private static String informeJson(long id, long pacienteId) {
        return "{\"id\":" + id
                + ",\"solicitudId\":" + (id + 10)
                + ",\"pacienteId\":" + pacienteId
                + ",\"tipoPruebaId\":3"
                + ",\"hallazgos\":\"hallazgos\""
                + ",\"conclusion\":\"conclusion\""
                + ",\"recomendaciones\":null"
                + ",\"realizadoPor\":\"medico\""
                + ",\"fechaCreacion\":\"2026-12-10T12:00:00\"}";
    }

    private static void responder(
            com.sun.net.httpserver.HttpExchange exchange,
            int estado,
            String cuerpo) throws IOException {
        byte[] bytes = cuerpo.getBytes(StandardCharsets.UTF_8);
        if (estado == 204) {
            exchange.sendResponseHeaders(estado, -1);
            return;
        }
        exchange.getResponseHeaders().set(
                "Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(estado, bytes.length);
        exchange.getResponseBody().write(bytes);
    }
}
