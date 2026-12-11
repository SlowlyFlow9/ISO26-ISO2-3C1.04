package auditoria;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import paciente.Rol;
import paciente.Usuario;

class AuditoriaAccesosServidorHttpTest {

    private HttpServer servidor;
    private AccesosAuditoriaRepositorioMemoria repositorio;
    private HttpClient cliente;

    @BeforeEach
    void preparar() throws Exception {
        repositorio = new AccesosAuditoriaRepositorioMemoria();
        AuditoriaAccesosService servicio =
                new AuditoriaAccesosServiceImpl(repositorio);
        servidor = new ServidorHttpAuditable(
                HttpServer.create(
                        new InetSocketAddress("127.0.0.1", 0), 0),
                servicio);
        servidor.createContext("/citas", exchange -> responder(
                exchange,
                exchange.getRequestURI().getPath()
                        .endsWith("/no-encontrada")
                        ? 404
                        : "MEDICO".equals(
                        exchange.getRequestHeaders()
                                .getFirst("X-Rol"))
                        ? 200 : 403));
        servidor.createContext("/informes", exchange ->
                responder(exchange, 403));
        servidor.createContext("/configuracion", exchange ->
                responder(exchange, 200));
        AuditoriaAccesosServidorHttp.registrar(
                servidor, servicio);
        servidor.start();
        cliente = HttpClient.newHttpClient();
    }

    @AfterEach
    void cerrar() {
        if (servidor != null) {
            servidor.stop(0);
        }
    }

    @Test
    void registraConsultasPermitidasYDenegadasSinGuardarLaQuery()
            throws Exception {
        HttpResponse<String> permitida = pedir(
                "/citas/12",
                "GET",
                "medico",
                "MEDICO");
        HttpResponse<String> denegada = pedir(
                "/informes?pacienteId=7&nombre=contenido-clinico",
                "GET",
                "paciente",
                "PACIENTE");

        assertEquals(200, permitida.statusCode());
        assertEquals(403, denegada.statusCode());
        assertEquals(2, repositorio.listar().size());

        AccesoClinico permitidaRegistrada =
                repositorio.listar().stream()
                        .filter(acceso -> acceso.resultado()
                                == ResultadoAcceso.PERMITIDO)
                        .findFirst().orElseThrow();
        AccesoClinico denegadaRegistrada =
                repositorio.listar().stream()
                        .filter(acceso -> acceso.resultado()
                                == ResultadoAcceso.DENEGADO)
                        .findFirst().orElseThrow();
        assertEquals(12L, permitidaRegistrada.recursoId());
        assertEquals(ResultadoAcceso.PERMITIDO,
                permitidaRegistrada.resultado());
        assertEquals(7L, denegadaRegistrada.recursoId());
        assertEquals(ResultadoAcceso.DENEGADO,
                denegadaRegistrada.resultado());
    }

    @Test
    void noAuditaEscriturasRutasNoClinicasNiErroresNoAutorizados()
            throws Exception {
        pedir("/citas/9", "POST", "medico", "MEDICO");
        pedir("/configuracion", "GET", "admin", "ADMINISTRADOR");
        pedir("/citas/no-encontrada", "GET", "medico", "MEDICO");

        assertTrue(repositorio.listar().isEmpty());
    }

    @Test
    void soloAdministradorPuedeConsultarElHistorial()
            throws Exception {
        pedir("/citas/10", "GET", "medico", "MEDICO");

        HttpResponse<String> permitida = pedir(
                "/auditoria/accesos",
                "GET",
                "admin",
                "ADMINISTRADOR");
        HttpResponse<String> denegada = pedir(
                "/auditoria/accesos",
                "GET",
                "medico",
                "MEDICO");

        assertEquals(200, permitida.statusCode());
        assertTrue(permitida.body().contains("\"recursoId\":10"));
        assertFalse(permitida.body().contains("contenido-clinico"));
        assertEquals(403, denegada.statusCode());
        assertEquals(1, repositorio.listar().size());
    }

    @Test
    void rechazaMetodosDistintosDeGetEnLaConsultaDeAuditoria()
            throws Exception {
        HttpResponse<String> respuesta = pedir(
                "/auditoria/accesos",
                "POST",
                "admin",
                "ADMINISTRADOR");

        assertEquals(405, respuesta.statusCode());
    }

    @Test
    void wrapperDelegaOperacionesDelServidor() throws Exception {
        servidor.stop(0);
        servidor = null;
        HttpServer sinEnlace = HttpServer.create();
        ServidorHttpAuditable wrapper =
                new ServidorHttpAuditable(
                        sinEnlace,
                        new AuditoriaAccesosServiceImpl(
                                repositorio));
        var executor = java.util.concurrent.Executors
                .newSingleThreadExecutor();
        try {
            wrapper.setExecutor(executor);
            assertEquals(executor, wrapper.getExecutor());
            wrapper.bind(
                    new InetSocketAddress("127.0.0.1", 0), 0);
            wrapper.createContext("/");
            var contexto = wrapper.createContext("/configuracion");
            contexto.setHandler(exchange -> responder(exchange, 200));
            wrapper.removeContext(contexto);
            wrapper.removeContext("/");
            assertTrue(wrapper.getAddress().getPort() > 0);
            wrapper.start();
        } finally {
            wrapper.stop(0);
            executor.shutdownNow();
        }
    }

    private HttpResponse<String> pedir(
            String ruta,
            String metodo,
            String usuario,
            String rol) throws Exception {
        HttpRequest.Builder peticion = HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:"
                        + servidor.getAddress().getPort() + ruta))
                .header("X-Usuario", usuario)
                .header("X-Rol", rol);
        if ("GET".equals(metodo)) {
            peticion.GET();
        } else {
            peticion.method(
                    metodo,
                    HttpRequest.BodyPublishers.noBody());
        }
        return cliente.send(
                peticion.build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private static void responder(
            com.sun.net.httpserver.HttpExchange exchange,
            int codigo) throws java.io.IOException {
        byte[] respuesta = "{}".getBytes(
                java.nio.charset.StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(codigo, respuesta.length);
        try (var salida = exchange.getResponseBody()) {
            salida.write(respuesta);
        }
    }
}
