package integracion;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AdmisionClienteHttpTest {

    private HttpServer servidor;
    private AdmisionClienteHttp cliente;
    private SistemaHospitalario sistema;

    private String cuerpo;
    private int estado;

    @BeforeEach
    void preparar() throws IOException {

        cuerpo = "[]";
        estado = 200;

        servidor = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0);

        servidor.createContext("/pacientes", exchange -> {

            byte[] respuesta = cuerpo.getBytes(
                    StandardCharsets.UTF_8);

            exchange.sendResponseHeaders(
                    estado, respuesta.length);

            try (var salida = exchange.getResponseBody()) {
                salida.write(respuesta);
            } finally {
                exchange.close();
            }
        });

        servidor.start();

        cliente = new AdmisionClienteHttp();

        sistema = new SistemaHospitalario(
                1, "Admisión", "ADMISION",
                "http://127.0.0.1:"
                        + servidor.getAddress().getPort(),
                true);
    }

    @AfterEach
    void cerrar() {
        servidor.stop(0);
    }

    @Test
    void recibeListaVacia() throws Exception {

        assertTrue(cliente.consultar(sistema).isEmpty());
    }

    @Test
    void recibePacienteValido() throws Exception {

        cuerpo = """
                [
                    {
                        "nombre": "Ana",
                        "apellidos": "Prueba",
                        "dni": "12345678A",
                        "fechaNacimiento": "1990-01-01",
                        "telefono": "600123456"
                    }
                ]
                """;

        var resultado = cliente.consultar(sistema);

        assertEquals(1, resultado.size());
        assertEquals("12345678A", resultado.getFirst().dni());
        assertEquals("Ana", resultado.getFirst().nombre());
    }

    @Test
    void rechazaErrorHttpExterno() {

        estado = 500;

        AdmisionException error = assertThrows(
                AdmisionException.class,
                () -> cliente.consultar(sistema));

        assertEquals(502, error.getEstado());
    }

    @Test
    void rechazaJsonIncorrecto() {

        cuerpo = "no-es-json";

        assertThrows(
                AdmisionException.class,
                () -> cliente.consultar(sistema));
    }

    @Test
    void rechazaRespuestaNula() {

        cuerpo = "null";

        assertThrows(
                AdmisionException.class,
                () -> cliente.consultar(sistema));
    }

    @Test
    void rechazaObjetoEnLugarDeLista() {

        cuerpo = "{}";

        assertThrows(
                AdmisionException.class,
                () -> cliente.consultar(sistema));
    }

    @Test
    void rechazaSistemaRemoto() {

        SistemaHospitalario remoto = new SistemaHospitalario(
                1, "Admisión", "ADMISION",
                "https://example.org", true);

        AdmisionException error = assertThrows(
                AdmisionException.class,
                () -> cliente.consultar(remoto));

        assertEquals(400, error.getEstado());
    }

    @Test
    void rechazaUrlIncorrecta() {

        SistemaHospitalario incorrecto = new SistemaHospitalario(
                1, "Admisión", "ADMISION",
                "http://[incorrecto", true);

        assertThrows(
                AdmisionException.class,
                () -> cliente.consultar(incorrecto));
    }

    @Test
    void admiteUrlConBarraFinal() throws Exception {

        SistemaHospitalario conBarra = new SistemaHospitalario(
                1, "Admisión", "ADMISION",
                sistema.url() + "/", true);

        assertTrue(cliente.consultar(conBarra).isEmpty());
    }

    @Test
    void rechazaUrlConConsulta() {

        SistemaHospitalario incorrecto = new SistemaHospitalario(
                1, "Admisión", "ADMISION",
                sistema.url() + "?dato=1", true);

        assertThrows(
                AdmisionException.class,
                () -> cliente.consultar(incorrecto));
    }

    @Test
    void rechazaUrlConFragmento() {

        SistemaHospitalario incorrecto = new SistemaHospitalario(
                1, "Admisión", "ADMISION",
                sistema.url() + "#fragmento", true);

        assertThrows(
                AdmisionException.class,
                () -> cliente.consultar(incorrecto));
    }

    @Test
    void rechazaUrlConCredenciales() {

        SistemaHospitalario incorrecto = new SistemaHospitalario(
                1, "Admisión", "ADMISION",
                "http://usuario@127.0.0.1:9000", true);

        assertThrows(
                AdmisionException.class,
                () -> cliente.consultar(incorrecto));
    }

    @Test
    void rechazaSistemaNulo() {

        AdmisionException error = assertThrows(
                AdmisionException.class,
                () -> cliente.consultar(null));

        assertEquals(400, error.getEstado());
    }

    @Test
    void rechazaUrlNula() {

        SistemaHospitalario incorrecto = new SistemaHospitalario(
                1, "Admisión", "ADMISION", null, true);

        assertThrows(
                AdmisionException.class,
                () -> cliente.consultar(incorrecto));
    }

    @Test
    void rechazaRespuestaDemasiadoGrande() {

        cuerpo = " ".repeat(5 * 1024 * 1024 + 1);

        AdmisionException error = assertThrows(
                AdmisionException.class,
                () -> cliente.consultar(sistema));

        assertEquals(502, error.getEstado());
    }
}