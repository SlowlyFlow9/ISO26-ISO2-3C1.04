package rol;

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

class RolesServidorHttpTest {

    private HttpServer servidor;

    private final HttpClient cliente =
            HttpClient.newHttpClient();

    @BeforeEach
    void preparar() throws Exception {

        servidor = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0);

        RolesServidorHttp.registrar(
                servidor,
                new RolesServiceImpl(
                        new RolesRepositorioMemoria()));

        servidor.start();
    }

    @AfterEach
    void cerrar() {

        if (servidor != null) {
            servidor.stop(0);
        }
    }

    private HttpResponse<String> pedir(
            String ruta, String metodo,
            String rol, String cuerpo)
            throws Exception {

        HttpRequest.Builder peticion = HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:"
                        + servidor.getAddress().getPort() + ruta))
                .header("X-Usuario", "admin")
                .header("Content-Type", "application/json");

        if (rol != null) {
            peticion.header("X-Rol", rol);
        }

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

    private String datos(String nombre) {

        return "{\"nombre\":\"" + nombre
                + "\",\"descripcion\":\"Descripción\"}";
    }

    @Test
    void listaLosRolesBasicos() throws Exception {

        var respuesta = pedir(
                "/roles", "GET", "ADMINISTRADOR", null);

        assertEquals(200, respuesta.statusCode());

        assertEquals(4, JsonParser.parseString(
                respuesta.body()).getAsJsonArray().size());
    }

    @Test
    void crearConsultarModificarYDesactivar()
            throws Exception {

        var creada = pedir(
                "/roles", "POST", "ADMINISTRADOR",
                datos("Supervisor"));

        assertEquals(201, creada.statusCode());

        String ruta = creada.headers()
                .firstValue("Location").orElseThrow();

        assertTrue(creada.body().contains(
                "\"activo\":true"));

        assertEquals(200, pedir(
                ruta, "GET", "ADMINISTRADOR", null)
                .statusCode());

        var modificada = pedir(
                ruta, "PUT", "ADMINISTRADOR",
                datos("Gestor"));

        assertEquals(200, modificada.statusCode());

        assertTrue(modificada.body().contains(
                "\"nombre\":\"Gestor\""));

        assertEquals(204, pedir(
                ruta, "DELETE", "ADMINISTRADOR", null)
                .statusCode());

        var consultada = pedir(
                ruta, "GET", "ADMINISTRADOR", null);

        assertEquals(200, consultada.statusCode());

        assertTrue(consultada.body().contains(
                "\"activo\":false"));
    }

    @Test
    void devuelveErrorSinPermiso() throws Exception {

        assertEquals(403, pedir(
                "/roles", "GET", "MEDICO", null)
                .statusCode());

        assertEquals(403, pedir(
                "/roles", "GET", null, null)
                .statusCode());

        assertEquals(403, pedir(
                "/roles", "GET", "INEXISTENTE", null)
                .statusCode());
    }

    @Test
    void devuelveErrorDatosInvalidos() throws Exception {

        assertEquals(400, pedir(
                "/roles", "POST", "ADMINISTRADOR",
                datos(" ")).statusCode());

        assertEquals(400, pedir(
                "/roles", "POST", "ADMINISTRADOR",
                "{").statusCode());

        assertEquals(400, pedir(
                "/roles/abc", "GET", "ADMINISTRADOR", null)
                .statusCode());

        assertEquals(400, pedir(
                "/roles/0", "GET", "ADMINISTRADOR", null)
                .statusCode());
    }

    @Test
    void devuelveErrorRolDuplicado() throws Exception {

        pedir("/roles", "POST", "ADMINISTRADOR",
                datos("Supervisor"));

        var respuesta = pedir(
                "/roles", "POST", "ADMINISTRADOR",
                datos("supervisor"));

        assertEquals(409, respuesta.statusCode());

        assertTrue(respuesta.body().contains(
                "ROL_DUPLICADO"));
    }

    @Test
    void devuelveErrorRolProtegido() throws Exception {

        var respuesta = pedir(
                "/roles/1", "DELETE", "ADMINISTRADOR", null);

        assertEquals(409, respuesta.statusCode());

        assertTrue(respuesta.body().contains(
                "ROL_PROTEGIDO"));

        assertEquals(409, pedir(
                "/roles/1", "PUT", "ADMINISTRADOR",
                datos("Nuevo")).statusCode());
    }

    @Test
    void devuelveErrorRolInexistente() throws Exception {

        assertEquals(404, pedir(
                "/roles/999", "GET", "ADMINISTRADOR", null)
                .statusCode());
    }

    @Test
    void devuelveErrorMetodoNoPermitido() throws Exception {

        assertEquals(405, pedir(
                "/roles", "PUT", "ADMINISTRADOR",
                datos("Gestor")).statusCode());

        assertEquals(405, pedir(
                "/roles/1", "POST", "ADMINISTRADOR",
                datos("Gestor")).statusCode());
    }

    @Test
    void devuelveErrorRutaInexistente() throws Exception {

        assertEquals(404, pedir(
                "/roles-otra", "GET", "ADMINISTRADOR", null)
                .statusCode());
    }
}