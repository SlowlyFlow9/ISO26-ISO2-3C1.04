package integracion;

import static org.junit.jupiter.api.Assertions.*;

import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;

class SistemasHospitalariosServidorHttpTest {

    private HttpServer servidor;

    private final HttpClient cliente = HttpClient.newHttpClient();

    @BeforeEach
    void preparar() throws Exception {
        servidor = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0);
        SistemasHospitalariosServidorHttp.registrar(
                servidor,
                new SistemasHospitalariosServiceImpl(
                        new SistemasHospitalariosRepositorioMemoria()));
        servidor.start();
    }

    @AfterEach
    void cerrar() {
        if (servidor != null) {
            servidor.stop(0);
        }
    }

    private HttpResponse<String> pedir(
            String ruta, String metodo, String rol, String cuerpo)
            throws Exception {
        HttpRequest.Builder peticion = HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:"
                        + servidor.getAddress().getPort() + ruta))
                .header("Content-Type", "application/json");
        if (rol != null) {
            peticion.header("X-Rol", rol);
        }
        peticion.header("X-Usuario", "admin");
        if (cuerpo == null) {
            peticion.method(metodo,
                    HttpRequest.BodyPublishers.noBody());
        } else {
            peticion.method(metodo,
                    HttpRequest.BodyPublishers.ofString(cuerpo));
        }
        return cliente.send(
                peticion.build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private String datos(
            String nombre, String tipo, String url, boolean activo) {
        return "{\"nombre\":\"" + nombre
                + "\",\"tipo\":\"" + tipo
                + "\",\"url\":\"" + url
                + "\",\"activo\":" + activo + "}";
    }

    @Test
    void listaCatalogoVacio() throws Exception {
        var respuesta = pedir(
                "/sistemas-hospitalarios", "GET",
                "ADMINISTRADOR", null);

        assertEquals(200, respuesta.statusCode());
        assertEquals(0, JsonParser.parseString(
                respuesta.body()).getAsJsonArray().size());
    }

    @Test
    void creaListaYModificaConfiguracion() throws Exception {
        var creada = pedir(
                "/sistemas-hospitalarios", "POST",
                "ADMINISTRADOR",
                datos("Hospital", "RIS",
                        "https://ris.example.org", false));

        assertEquals(201, creada.statusCode());
        assertEquals("/sistemas-hospitalarios/1",
                creada.headers().firstValue("Location").orElseThrow());
        assertTrue(creada.body().contains("\"activo\":true"));

        var listada = pedir(
                "/sistemas-hospitalarios", "GET",
                "ADMINISTRADOR", null);
        assertEquals(200, listada.statusCode());
        assertEquals(1, JsonParser.parseString(
                listada.body()).getAsJsonArray().size());

        var modificada = pedir(
                "/sistemas-hospitalarios/1", "PUT",
                "ADMINISTRADOR",
                datos("Hospital nuevo", "HIS",
                        "http://his.example.org", false));
        assertEquals(200, modificada.statusCode());
        assertTrue(modificada.body().contains(
                "\"nombre\":\"Hospital nuevo\""));
        assertTrue(modificada.body().contains("\"activo\":false"));

        var resultado = pedir(
                "/sistemas-hospitalarios", "GET",
                "ADMINISTRADOR", null);
        assertEquals(1, JsonParser.parseString(
                resultado.body()).getAsJsonArray().size());
        assertTrue(resultado.body().contains("\"activo\":false"));
    }

    @Test
    void rechazaUsuariosSinPermiso() throws Exception {
        assertEquals(403, pedir(
                "/sistemas-hospitalarios", "GET",
                "MEDICO", null).statusCode());
        assertEquals(403, pedir(
                "/sistemas-hospitalarios", "POST",
                null, datos("Hospital", "RIS",
                        "https://ris.example.org", true)).statusCode());
        assertEquals(403, pedir(
                "/sistemas-hospitalarios/1", "PUT",
                "MEDICO", datos("Hospital", "RIS",
                        "https://ris.example.org", true)).statusCode());
    }

    @Test
    void devuelveErrorParaDatosInvalidos() throws Exception {
        var respuesta = pedir(
                "/sistemas-hospitalarios", "POST",
                "ADMINISTRADOR",
                datos(" ", "RIS", "https://ris.example.org", true));
        assertEquals(400, respuesta.statusCode());
        assertTrue(respuesta.body().contains("DATOS_INVALIDOS"));

        assertEquals(400, pedir(
                "/sistemas-hospitalarios", "POST",
                "ADMINISTRADOR", "{").statusCode());

        assertEquals(400, pedir(
                "/sistemas-hospitalarios/no-id", "PUT",
                "ADMINISTRADOR", null).statusCode());
    }

    @Test
    void informaSistemaInexistente() throws Exception {
        assertEquals(404, pedir(
                "/sistemas-hospitalarios/999", "PUT",
                "ADMINISTRADOR",
                datos("Hospital", "RIS",
                        "https://ris.example.org", true))
                .statusCode());
    }

    @Test
    void devuelveMetodoNoPermitido() throws Exception {
        assertEquals(405, pedir(
                "/sistemas-hospitalarios", "DELETE",
                "ADMINISTRADOR", null).statusCode());
        assertEquals(405, pedir(
                "/sistemas-hospitalarios/1", "POST",
                "ADMINISTRADOR", null).statusCode());
    }

    @Test
    void devuelveRutaInexistente() throws Exception {
        assertEquals(404, pedir(
                "/sistemas-hospitalarios-otra", "GET",
                "ADMINISTRADOR", null).statusCode());
    }
}
