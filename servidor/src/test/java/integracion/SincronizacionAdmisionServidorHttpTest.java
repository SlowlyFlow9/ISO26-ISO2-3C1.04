package integracion;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

import com.google.gson.Gson;
import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import paciente.PacientesRepositorioMemoria;
import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

class SincronizacionAdmisionServidorHttpTest {

    private HttpServer servidor;
    private HttpClient cliente;
    private String base;
    private int errorSimulado;

    @BeforeEach
    void preparar() throws IOException {

        servidor = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0);

        SincronizacionAdmisionService servicio =
                new SincronizacionAdmisionService(
                        new SistemasHospitalariosRepositorioMemoria(),
                        new PacientesRepositorioMemoria(),
                        new AdmisionClienteHttp()) {

                    @Override
                    public ResultadoSincronizacionAdmision sincronizarPacientes(
                            Usuario usuario)
                            throws SinPermisoException, AdmisionException {

                        if (usuario == null
                                || usuario.rol() != Rol.ADMINISTRADOR) {

                            throw new SinPermisoException(
                                    "Usuario sin permisos");
                        }

                        if (errorSimulado != 0) {

                            throw new AdmisionException(
                                    errorSimulado,
                                    "Error de sincronización");
                        }

                        return new ResultadoSincronizacionAdmision(
                                2, 1, 3);
                    }
                };

        SincronizacionAdmisionServidorHttp.registrar(
                servidor, servicio);

        servidor.start();

        cliente = HttpClient.newHttpClient();

        base = "http://127.0.0.1:"
                + servidor.getAddress().getPort();
    }

    @AfterEach
    void cerrar() {

        cliente.close();
        servidor.stop(0);
    }

    private HttpResponse<String> peticion(
            String ruta,
            String metodo,
            String nombre,
            String rol) throws Exception {

        HttpRequest.Builder builder = HttpRequest.newBuilder(
                URI.create(base + ruta));

        if (nombre != null) {
            builder.header("X-Usuario", nombre);
        }

        if (rol != null) {
            builder.header("X-Rol", rol);
        }

        builder.method(
                metodo,
                HttpRequest.BodyPublishers.noBody());

        return cliente.send(
                builder.build(),
                HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void sincronizacionCorrecta() throws Exception {

        var respuesta = peticion(
                "/admision/sincronizar",
                "POST", "admin", "ADMINISTRADOR");

        assertEquals(200, respuesta.statusCode());

        var resultado = new Gson().fromJson(
                respuesta.body(),
                ResultadoSincronizacionAdmision.class);

        assertEquals(2, resultado.incorporados());
        assertEquals(1, resultado.actualizados());
        assertEquals(3, resultado.sinCambios());
    }

    @Test
    void devuelveJson() throws Exception {

        var respuesta = peticion(
                "/admision/sincronizar",
                "POST", "admin", "ADMINISTRADOR");

        assertTrue(respuesta.headers()
                .firstValue("Content-Type")
                .orElse("")
                .contains("application/json"));
    }

    @Test
    void rechazaMetodoGet() throws Exception {

        assertEquals(405, peticion(
                "/admision/sincronizar",
                "GET", "admin", "ADMINISTRADOR")
                .statusCode());
    }

    @Test
    void rechazaRutaInexistente() throws Exception {

        assertEquals(404, peticion(
                "/admision/inexistente",
                "POST", "admin", "ADMINISTRADOR")
                .statusCode());
    }

    @Test
    void rechazaRolSinPermisos() throws Exception {

        assertEquals(403, peticion(
                "/admision/sincronizar",
                "POST", "usuario", "PERSONAL_ADMINISTRATIVO")
                .statusCode());
    }

    @Test
    void rechazaUsuarioAusente() throws Exception {

        assertEquals(403, peticion(
                "/admision/sincronizar",
                "POST", null, "ADMINISTRADOR")
                .statusCode());
    }

    @Test
    void rechazaRolAusente() throws Exception {

        assertEquals(403, peticion(
                "/admision/sincronizar",
                "POST", "admin", null)
                .statusCode());
    }

    @Test
    void rechazaRolDesconocido() throws Exception {

        assertEquals(403, peticion(
                "/admision/sincronizar",
                "POST", "admin", "INEXISTENTE")
                .statusCode());
    }

    @Test
    void rechazaNombreVacio() throws Exception {

        assertEquals(403, peticion(
                "/admision/sincronizar",
                "POST", "", "ADMINISTRADOR")
                .statusCode());
    }

    @Test
    void devuelveErrorComunicacion() throws Exception {

        errorSimulado = 502;

        assertEquals(502, peticion(
                "/admision/sincronizar",
                "POST", "admin", "ADMINISTRADOR")
                .statusCode());
    }

    @Test
    void devuelveErrorSinSistemaConfigurado() throws Exception {

        errorSimulado = 503;

        assertEquals(503, peticion(
                "/admision/sincronizar",
                "POST", "admin", "ADMINISTRADOR")
                .statusCode());
    }

    @Test
    void devuelveErrorConflicto() throws Exception {

        errorSimulado = 409;

        assertEquals(409, peticion(
                "/admision/sincronizar",
                "POST", "admin", "ADMINISTRADOR")
                .statusCode());
    }

    @Test
    void devuelveErrorUrlIncorrecta() throws Exception {

        errorSimulado = 400;

        assertEquals(400, peticion(
                "/admision/sincronizar",
                "POST", "admin", "ADMINISTRADOR")
                .statusCode());
    }

    @Test
    void sincronizacionCompletaConSistemaExterno()
            throws Exception {

        HttpServer admision = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0);

        HttpServer servidorReal = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0);

        try {

            admision.createContext("/pacientes", exchange -> {

                String json = """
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

                byte[] bytes = json.getBytes(
                        StandardCharsets.UTF_8);

                exchange.sendResponseHeaders(
                        200, bytes.length);

                try (var salida = exchange.getResponseBody()) {
                    salida.write(bytes);
                } finally {
                    exchange.close();
                }
            });

            admision.start();

            SistemasHospitalariosRepositorioMemoria sistemas =
                    new SistemasHospitalariosRepositorioMemoria();

            PacientesRepositorioMemoria pacientes =
                    new PacientesRepositorioMemoria();

            sistemas.guardar(new SistemaHospitalario(
                    0, "Admisión", "ADMISION",
                    "http://127.0.0.1:"
                            + admision.getAddress().getPort(),
                    true));

            SincronizacionAdmisionService servicio =
                    new SincronizacionAdmisionService(
                            sistemas,
                            pacientes,
                            new AdmisionClienteHttp());

            SincronizacionAdmisionServidorHttp.registrar(
                    servidorReal, servicio);

            servidorReal.start();

            String url = "http://127.0.0.1:"
                    + servidorReal.getAddress().getPort()
                    + "/admision/sincronizar";

            HttpRequest solicitud = HttpRequest.newBuilder(
                    URI.create(url))
                    .header("X-Usuario", "admin")
                    .header("X-Rol", "ADMINISTRADOR")
                    .POST(HttpRequest.BodyPublishers.noBody())
                    .build();

            var respuesta = cliente.send(
                    solicitud,
                    HttpResponse.BodyHandlers.ofString());

            assertEquals(200, respuesta.statusCode());

            var resultado = new Gson().fromJson(
                    respuesta.body(),
                    ResultadoSincronizacionAdmision.class);

            assertEquals(1, resultado.incorporados());
            assertEquals(1, pacientes.todos().size());

            assertEquals(
                    "Ana",
                    pacientes.todos().getFirst().getNombre());

            // Una nueva sincronización no debe duplicar el paciente.
            var segundaRespuesta = cliente.send(
                    solicitud,
                    HttpResponse.BodyHandlers.ofString());

            assertEquals(200, segundaRespuesta.statusCode());

            var segundoResultado = new Gson().fromJson(
                    segundaRespuesta.body(),
                    ResultadoSincronizacionAdmision.class);

            assertEquals(1, segundoResultado.sinCambios());
            assertEquals(0, segundoResultado.incorporados());
            assertEquals(1, pacientes.todos().size());

        } finally {

            servidorReal.stop(0);
            admision.stop(0);
        }
    }
}