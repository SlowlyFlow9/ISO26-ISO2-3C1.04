package reporte;

import static org.junit.jupiter.api.Assertions.*;

import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDateTime;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;

import cita.Cita;
import cita.CitasRepositorioMemoria;
import cita.EstadoCita;

class CancelacionesServidorHttpTest {

    private HttpServer servidor;
    private HttpClient cliente;
    private CitasRepositorioMemoria repositorio;
    private String urlBase;

    private static final String RUTA =
            "/reportes/cancelaciones";

    private static final String PERIODO =
            "?desde=2026-12-01&hasta=2026-12-31";

    private static final String ADMINISTRATIVO =
            "PERSONAL_ADMINISTRATIVO";

    @BeforeEach
    void preparar() throws Exception {

        repositorio = new CitasRepositorioMemoria();

        servidor = HttpServer.create(
                new InetSocketAddress(0), 0);

        CancelacionesServidorHttp.registrar(
                servidor,
                new CancelacionesServiceImpl(repositorio));

        servidor.start();

        cliente = HttpClient.newHttpClient();

        urlBase = "http://localhost:"
                + servidor.getAddress().getPort();
    }

    @AfterEach
    void cerrar() {

        servidor.stop(0);
    }

    private HttpResponse<String> peticion(
            String ruta,
            String metodo,
            String usuario,
            String rol) throws Exception {

        HttpRequest.Builder constructor =
                HttpRequest.newBuilder(
                        URI.create(urlBase + ruta));

        if (usuario != null) {
            constructor.header("X-Usuario", usuario);
        }

        if (rol != null) {
            constructor.header("X-Rol", rol);
        }

        constructor.method(
                metodo,
                HttpRequest.BodyPublishers.noBody());

        return cliente.send(
                constructor.build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> consultar(
            String ruta) throws Exception {

        return peticion(
                ruta,
                "GET",
                "administrativo",
                ADMINISTRATIVO);
    }

    private void guardarCancelacion() {

        Cita cita = new Cita();

        cita.setPacienteId(1L);
        cita.setMedicoId(1L);
        cita.setTipoPruebaId(1L);
        cita.setEstado(EstadoCita.CANCELADA);

        cita.setFechaHora(
                LocalDateTime.of(
                        2026, 12, 5, 10, 0));

        repositorio.guardar(cita);
    }

    @Test
    void devuelveInformeCorrectamente() throws Exception {

        guardarCancelacion();

        HttpResponse<String> respuesta =
                consultar(RUTA + PERIODO);

        assertEquals(200, respuesta.statusCode());

        JsonObject json = JsonParser.parseString(
                respuesta.body()).getAsJsonObject();

        assertEquals(1L,
                json.get("totalCancelaciones").getAsLong());

        assertEquals(1,
                json.getAsJsonArray("detalle").size());
    }

    @Test
    void devuelveInformeVacio() throws Exception {

        HttpResponse<String> respuesta =
                consultar(RUTA + PERIODO);

        assertEquals(200, respuesta.statusCode());

        JsonObject json = JsonParser.parseString(
                respuesta.body()).getAsJsonObject();

        assertEquals(0L,
                json.get("totalCancelaciones").getAsLong());

        assertTrue(
                json.getAsJsonArray("detalle").isEmpty());
    }

    @Test
    void devuelveContenidoJson() throws Exception {

        HttpResponse<String> respuesta =
                consultar(RUTA + PERIODO);

        assertTrue(respuesta.headers()
                .firstValue("Content-Type")
                .orElse("")
                .contains("application/json"));
    }

    @Test
    void rechazaPeticionSinParametros() throws Exception {

        assertEquals(400,
                consultar(RUTA).statusCode());
    }

    @Test
    void rechazaFechaInicialAusente() throws Exception {

        assertEquals(400,
                consultar(RUTA
                        + "?hasta=2026-12-31").statusCode());
    }

    @Test
    void rechazaFechaFinalAusente() throws Exception {

        assertEquals(400,
                consultar(RUTA
                        + "?desde=2026-12-01").statusCode());
    }

    @Test
    void rechazaFechaConFormatoIncorrecto() throws Exception {

        assertEquals(400,
                consultar(RUTA
                        + "?desde=01-12-2026"
                        + "&hasta=2026-12-31").statusCode());
    }

    @Test
    void rechazaFechaInexistente() throws Exception {

        assertEquals(400,
                consultar(RUTA
                        + "?desde=2026-12-40"
                        + "&hasta=2026-12-31").statusCode());
    }

    @Test
    void rechazaIntervaloInvertido() throws Exception {

        assertEquals(400,
                consultar(RUTA
                        + "?desde=2026-12-31"
                        + "&hasta=2026-12-01").statusCode());
    }

    @Test
    void rechazaParametroDesconocido() throws Exception {

        assertEquals(400,
                consultar(RUTA + PERIODO
                        + "&otro=1").statusCode());
    }

    @Test
    void rechazaParametroDuplicado() throws Exception {

        assertEquals(400,
                consultar(RUTA + PERIODO
                        + "&desde=2026-12-02").statusCode());
    }

    @Test
    void rechazaParametroIncorrecto() throws Exception {

        assertEquals(400,
                consultar(RUTA + PERIODO
                        + "&incorrecto").statusCode());
    }

    @Test
    void rechazaUsuarioPaciente() throws Exception {

        assertEquals(403,
                peticion(RUTA + PERIODO,
                        "GET", "paciente",
                        "PACIENTE").statusCode());
    }

    @Test
    void rechazaPeticionSinUsuario() throws Exception {

        assertEquals(403,
                peticion(RUTA + PERIODO,
                        "GET", null,
                        ADMINISTRATIVO).statusCode());
    }

    @Test
    void rechazaUsuarioVacio() throws Exception {

        assertEquals(403,
                peticion(RUTA + PERIODO,
                        "GET", "",
                        ADMINISTRATIVO).statusCode());
    }

    @Test
    void rechazaPeticionSinRol() throws Exception {

        assertEquals(403,
                peticion(RUTA + PERIODO,
                        "GET", "usuario",
                        null).statusCode());
    }

    @Test
    void rechazaRolDesconocido() throws Exception {

        assertEquals(403,
                peticion(RUTA + PERIODO,
                        "GET", "usuario",
                        "DESCONOCIDO").statusCode());
    }

    @Test
    void rechazaMetodoPost() throws Exception {

        assertEquals(405,
                peticion(RUTA + PERIODO,
                        "POST", "administrativo",
                        ADMINISTRATIVO).statusCode());
    }

    @Test
    void rechazaRutaInexistente() throws Exception {

        assertEquals(404,
                consultar(RUTA
                        + "/otra" + PERIODO).statusCode());
    }

    @Test
    void devuelveErrorInternoSiFallaServicio()
            throws Exception {

        servidor.removeContext(RUTA);

        CancelacionesServidorHttp.registrar(
                servidor,
                (usuario, desde, hasta) -> {
                    throw new IllegalStateException(
                            "Error de prueba");
                });

        assertEquals(500,
                consultar(RUTA + PERIODO).statusCode());
    }
}