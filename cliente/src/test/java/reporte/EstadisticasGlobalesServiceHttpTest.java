package reporte;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonNull;

import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import paciente.Rol;
import paciente.Usuario;
import paciente.SinPermisoException;
import paciente.ServicioNoDisponibleException;

import static org.junit.jupiter.api.Assertions.*;

class EstadisticasGlobalesServiceHttpTest {

    private static final Gson GSON = new Gson();

    private static final Usuario ADMIN =
            new Usuario("Administrador", Rol.ADMINISTRADOR);

    private static final EstadisticasGlobales DATOS =
            new EstadisticasGlobales(
                    10, 8, 2,
                    20, 5, 6, 7, 2,
                    15, 4, 5, 2, 4);

    private HttpServer servidor;

    private String urlBase;

    private EstadisticasGlobalesServiceHttp servicio;

    private final AtomicInteger peticiones =
            new AtomicInteger();

    private final AtomicReference<String> metodo =
            new AtomicReference<>();

    private final AtomicReference<String> ruta =
            new AtomicReference<>();

    private final AtomicReference<String> consulta =
            new AtomicReference<>();

    private final AtomicReference<String> usuarioRecibido =
            new AtomicReference<>();

    private final AtomicReference<String> rolRecibido =
            new AtomicReference<>();

    private final AtomicReference<String> accept =
            new AtomicReference<>();

    @BeforeEach
    void preparar() throws IOException {

        servidor = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0);

        servidor.start();

        urlBase = "http://127.0.0.1:"
                + servidor.getAddress().getPort();

        servicio = new EstadisticasGlobalesServiceHttp(
                urlBase);
    }

    @AfterEach
    void cerrar() {

        if (servidor != null) {
            servidor.stop(0);
        }
    }

    private void responder(int estado, String cuerpo) {

        servidor.createContext(
                "/estadisticas/globales", exchange -> {

                    peticiones.incrementAndGet();

                    metodo.set(exchange.getRequestMethod());

                    ruta.set(exchange.getRequestURI().getPath());

                    consulta.set(exchange.getRequestURI()
                            .getRawQuery());

                    usuarioRecibido.set(exchange
                            .getRequestHeaders()
                            .getFirst("X-Usuario"));

                    rolRecibido.set(exchange
                            .getRequestHeaders()
                            .getFirst("X-Rol"));

                    accept.set(exchange
                            .getRequestHeaders()
                            .getFirst("Accept"));

                    byte[] bytes = cuerpo.getBytes(
                            StandardCharsets.UTF_8);

                    exchange.getResponseHeaders().set(
                            "Content-Type",
                            "application/json");

                    exchange.sendResponseHeaders(
                            estado, bytes.length);

                    try (var salida =
                            exchange.getResponseBody()) {

                        salida.write(bytes);
                    }

                    exchange.close();
                });
    }

    private JsonObject jsonValido() {

        return JsonParser.parseString(
                GSON.toJson(DATOS)).getAsJsonObject();
    }

    @Test
    void obtieneEstadisticasCorrectamente()
            throws Exception {

        responder(200, GSON.toJson(DATOS));

        assertEquals(DATOS,
                servicio.generarEstadisticasGlobales(ADMIN));
    }

    @Test
    void enviaMetodoRutaYHeadersCorrectos()
            throws Exception {

        responder(200, GSON.toJson(DATOS));

        servicio.generarEstadisticasGlobales(ADMIN);

        assertEquals("GET", metodo.get());
        assertEquals("/estadisticas/globales", ruta.get());
        assertNull(consulta.get());
        assertEquals("Administrador", usuarioRecibido.get());
        assertEquals("ADMINISTRADOR", rolRecibido.get());
        assertEquals("application/json", accept.get());
        assertEquals(1, peticiones.get());
    }

    @Test
    void sistemaSinDatos() throws Exception {

        EstadisticasGlobales vacias =
                new EstadisticasGlobales(
                        0, 0, 0,
                        0, 0, 0, 0, 0,
                        0, 0, 0, 0, 0);

        responder(200, GSON.toJson(vacias));

        assertEquals(vacias,
                servicio.generarEstadisticasGlobales(ADMIN));
    }

    @Test
    void aceptaBarraFinal() throws Exception {

        responder(200, GSON.toJson(DATOS));

        servicio = new EstadisticasGlobalesServiceHttp(
                urlBase + "/");

        assertEquals(DATOS,
                servicio.generarEstadisticasGlobales(ADMIN));
    }

    @Test
    void aceptaEspaciosEnDireccion() throws Exception {

        responder(200, GSON.toJson(DATOS));

        servicio = new EstadisticasGlobalesServiceHttp(
                "  " + urlBase + "  ");

        assertEquals(DATOS,
                servicio.generarEstadisticasGlobales(ADMIN));
    }

    @Test
    void direccionNula() {

        assertThrows(IllegalArgumentException.class, () ->
                new EstadisticasGlobalesServiceHttp(null));
    }

    @Test
    void direccionVacia() {

        assertThrows(IllegalArgumentException.class, () ->
                new EstadisticasGlobalesServiceHttp(""));
    }

    @Test
    void direccionConEspacios() {

        assertThrows(IllegalArgumentException.class, () ->
                new EstadisticasGlobalesServiceHttp("   "));
    }

    @Test
    void usuarioSinPermisoNoEnviaPeticion() {

        responder(200, GSON.toJson(DATOS));

        Usuario medico = new Usuario(
                "Medico", Rol.MEDICO);

        assertThrows(SinPermisoException.class, () ->
                servicio.generarEstadisticasGlobales(medico));

        assertEquals(0, peticiones.get());
    }

    @Test
    void servidorDeniegaPermiso() {

        responder(403,
                "{\"mensaje\":\"Acceso denegado\"}");

        SinPermisoException error =
                assertThrows(SinPermisoException.class, () ->
                        servicio.generarEstadisticasGlobales(
                                ADMIN));

        assertEquals("Acceso denegado", error.getMessage());
    }

    @Test
    void respuesta400() {

        responder(400,
                "{\"mensaje\":\"Petición incorrecta\"}");

        assertThrows(IllegalArgumentException.class, () ->
                servicio.generarEstadisticasGlobales(ADMIN));
    }

    @Test
    void respuesta404() {

        responder(404,
                "{\"mensaje\":\"Ruta inexistente\"}");

        assertThrows(ServicioNoDisponibleException.class, () ->
                servicio.generarEstadisticasGlobales(ADMIN));
    }

    @Test
    void respuesta500() {

        responder(500,
                "{\"mensaje\":\"Error interno\"}");

        ServicioNoDisponibleException error =
                assertThrows(
                        ServicioNoDisponibleException.class,
                        () -> servicio
                                .generarEstadisticasGlobales(
                                        ADMIN));

        assertEquals("Error interno", error.getMessage());
    }

    @Test
    void errorSinMensaje() {

        responder(500, "{}");

        ServicioNoDisponibleException error =
                assertThrows(
                        ServicioNoDisponibleException.class,
                        () -> servicio
                                .generarEstadisticasGlobales(
                                        ADMIN));

        assertEquals("Error HTTP 500", error.getMessage());
    }

    @Test
    void errorConMensajeNulo() {

        responder(500, "{\"mensaje\":null}");

        ServicioNoDisponibleException error =
                assertThrows(
                        ServicioNoDisponibleException.class,
                        () -> servicio
                                .generarEstadisticasGlobales(
                                        ADMIN));

        assertEquals("Error HTTP 500", error.getMessage());
    }

    @Test
    void errorConRespuestaNoJson() {

        responder(500, "Error inesperado");

        ServicioNoDisponibleException error =
                assertThrows(
                        ServicioNoDisponibleException.class,
                        () -> servicio
                                .generarEstadisticasGlobales(
                                        ADMIN));

        assertEquals("Error HTTP 500", error.getMessage());
    }

    @Test
    void respuesta200NoJson() {

        responder(200, "Respuesta incorrecta");

        assertThrows(ServicioNoDisponibleException.class, () ->
                servicio.generarEstadisticasGlobales(ADMIN));
    }

    @Test
    void respuestaNula() {

        responder(200, "null");

        assertThrows(ServicioNoDisponibleException.class, () ->
                servicio.generarEstadisticasGlobales(ADMIN));
    }

    @Test
    void respuestaEsArray() {

        responder(200, "[]");

        assertThrows(ServicioNoDisponibleException.class, () ->
                servicio.generarEstadisticasGlobales(ADMIN));
    }

    @Test
    void faltaCampoObligatorio() {

        JsonObject json = jsonValido();

        json.remove("pacientesActivos");

        responder(200, json.toString());

        assertThrows(ServicioNoDisponibleException.class, () ->
                servicio.generarEstadisticasGlobales(ADMIN));
    }

    @Test
    void campoNulo() {

        JsonObject json = jsonValido();

        json.add("totalPacientes", JsonNull.INSTANCE);

        responder(200, json.toString());

        assertThrows(ServicioNoDisponibleException.class, () ->
                servicio.generarEstadisticasGlobales(ADMIN));
    }

    @Test
    void campoConTexto() {

        JsonObject json = jsonValido();

        json.addProperty("totalPacientes", "diez");

        responder(200, json.toString());

        assertThrows(ServicioNoDisponibleException.class, () ->
                servicio.generarEstadisticasGlobales(ADMIN));
    }

    @Test
    void campoNegativo() {

        JsonObject json = jsonValido();

        json.addProperty("pacientesActivos", -1);

        responder(200, json.toString());

        assertThrows(ServicioNoDisponibleException.class, () ->
                servicio.generarEstadisticasGlobales(ADMIN));
    }

    @Test
    void campoDecimal() {

        JsonObject json = jsonValido();

        json.addProperty("totalPacientes", 10.5);

        responder(200, json.toString());

        assertThrows(ServicioNoDisponibleException.class, () ->
                servicio.generarEstadisticasGlobales(ADMIN));
    }

    @Test
    void totalPacientesIncorrecto() {

        JsonObject json = jsonValido();

        json.addProperty("totalPacientes", 100);

        responder(200, json.toString());

        assertThrows(ServicioNoDisponibleException.class, () ->
                servicio.generarEstadisticasGlobales(ADMIN));
    }

    @Test
    void totalSolicitudesIncorrecto() {

        JsonObject json = jsonValido();

        json.addProperty("totalSolicitudes", 100);

        responder(200, json.toString());

        assertThrows(ServicioNoDisponibleException.class, () ->
                servicio.generarEstadisticasGlobales(ADMIN));
    }

    @Test
    void totalCitasIncorrecto() {

        JsonObject json = jsonValido();

        json.addProperty("totalCitas", 100);

        responder(200, json.toString());

        assertThrows(ServicioNoDisponibleException.class, () ->
                servicio.generarEstadisticasGlobales(ADMIN));
    }

    @Test
    void servidorNoDisponible() {

        servidor.stop(0);

        servidor = null;

        assertThrows(ServicioNoDisponibleException.class, () ->
                servicio.generarEstadisticasGlobales(ADMIN));
    }

    @Test
    void peticionInterrumpida() {

        responder(200, GSON.toJson(DATOS));

        Thread.currentThread().interrupt();

        try {

            assertThrows(
                    ServicioNoDisponibleException.class, () ->
                            servicio.generarEstadisticasGlobales(
                                    ADMIN));

            assertTrue(Thread.currentThread().isInterrupted());

        } finally {

            Thread.interrupted();
        }
    }
}