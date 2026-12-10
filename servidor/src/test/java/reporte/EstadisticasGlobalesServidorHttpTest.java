package reporte;

import static org.junit.jupiter.api.Assertions.*;

import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import paciente.Paciente;
import paciente.PacientesRepositorioMemoria;
import paciente.SinPermisoException;

import solicitud.SolicitudesRepositorioMemoria;
import cita.CitasRepositorioMemoria;

class EstadisticasGlobalesServidorHttpTest {

    private HttpServer servidor;
    private String url;

    private PacientesRepositorioMemoria pacientes;

    private final HttpClient cliente =
            HttpClient.newHttpClient();

    private final Gson gson = new Gson();

    @BeforeEach
    void preparar() throws Exception {

        pacientes = new PacientesRepositorioMemoria();

        EstadisticasGlobalesService servicio =
                new EstadisticasGlobalesServiceImpl(
                        pacientes,
                        new SolicitudesRepositorioMemoria(),
                        new CitasRepositorioMemoria());

        iniciarServidor(servicio);
    }

    private void iniciarServidor(
            EstadisticasGlobalesService servicio) throws Exception {

        servidor = HttpServer.create(
                new InetSocketAddress("localhost", 0), 0);

        EstadisticasGlobalesServidorHttp.registrar(
                servidor, servicio);

        servidor.start();

        url = "http://localhost:"
                + servidor.getAddress().getPort();
    }

    @AfterEach
    void cerrar() {

        if (servidor != null) {
            servidor.stop(0);
        }
    }

    private HttpResponse<String> peticion(
            String ruta,
            String metodo,
            String usuario,
            String rol) throws Exception {

        HttpRequest.Builder constructor =
                HttpRequest.newBuilder()
                        .uri(URI.create(url + ruta))
                        .method(metodo,
                                HttpRequest.BodyPublishers.noBody());

        if (usuario != null) {
            constructor.header("X-Usuario", usuario);
        }

        if (rol != null) {
            constructor.header("X-Rol", rol);
        }

        return cliente.send(
                constructor.build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private void comprobarError(
            HttpResponse<String> respuesta,
            int estado,
            String codigo) {

        assertEquals(estado, respuesta.statusCode());

        JsonObject json = JsonParser
                .parseString(respuesta.body())
                .getAsJsonObject();

        assertEquals(codigo,
                json.get("error").getAsString());

        assertTrue(json.has("mensaje"));
    }

    @Test
    void administradorPuedeConsultar() throws Exception {

        var respuesta = peticion(
                "/estadisticas/globales",
                "GET", "admin", "ADMINISTRADOR");

        assertEquals(200, respuesta.statusCode());

        EstadisticasGlobales resultado = gson.fromJson(
                respuesta.body(), EstadisticasGlobales.class);

        assertNotNull(resultado);
        assertEquals(0, resultado.totalPacientes());
        assertEquals(0, resultado.totalSolicitudes());
        assertEquals(0, resultado.totalCitas());
    }

    @Test
    void devuelveEstadisticasConDatos() throws Exception {

        Paciente paciente = new Paciente();
        paciente.setActivo(true);
        pacientes.guardar(paciente);

        var respuesta = peticion(
                "/estadisticas/globales",
                "GET", "admin", "ADMINISTRADOR");

        assertEquals(200, respuesta.statusCode());

        EstadisticasGlobales resultado = gson.fromJson(
                respuesta.body(), EstadisticasGlobales.class);

        assertEquals(1, resultado.totalPacientes());
        assertEquals(1, resultado.pacientesActivos());
        assertEquals(0, resultado.pacientesInactivos());
    }

    @Test
    void respuestaContieneTodosLosIndicadores() throws Exception {

        var respuesta = peticion(
                "/estadisticas/globales",
                "GET", "admin", "ADMINISTRADOR");

        JsonObject json = JsonParser
                .parseString(respuesta.body())
                .getAsJsonObject();

        assertEquals(13, json.size());

        assertTrue(json.has("totalPacientes"));
        assertTrue(json.has("pacientesActivos"));
        assertTrue(json.has("pacientesInactivos"));
        assertTrue(json.has("totalSolicitudes"));
        assertTrue(json.has("solicitudesPendientes"));
        assertTrue(json.has("solicitudesCitadas"));
        assertTrue(json.has("solicitudesRealizadas"));
        assertTrue(json.has("solicitudesAnuladas"));
        assertTrue(json.has("totalCitas"));
        assertTrue(json.has("citasProgramadas"));
        assertTrue(json.has("citasConfirmadas"));
        assertTrue(json.has("citasCanceladas"));
        assertTrue(json.has("citasRealizadas"));
    }

    @Test
    void respuestaNoContieneDatosPersonales() throws Exception {

        Paciente paciente = new Paciente();
        paciente.setNombre("NombreConfidencial");
        paciente.setDni("12345678Z");
        paciente.setEmail("privado@example.org");
        pacientes.guardar(paciente);

        var respuesta = peticion(
                "/estadisticas/globales",
                "GET", "admin", "ADMINISTRADOR");

        assertEquals(200, respuesta.statusCode());
        assertFalse(respuesta.body().contains("NombreConfidencial"));
        assertFalse(respuesta.body().contains("12345678Z"));
        assertFalse(respuesta.body().contains("privado@example.org"));
    }

    @Test
    void devuelveContenidoJson() throws Exception {

        var respuesta = peticion(
                "/estadisticas/globales",
                "GET", "admin", "ADMINISTRADOR");

        assertTrue(respuesta.headers()
                .firstValue("Content-Type")
                .orElse("")
                .contains("application/json"));
    }

    @Test
    void rechazaPaciente() throws Exception {

        comprobarError(peticion(
                "/estadisticas/globales",
                "GET", "paciente", "PACIENTE"),
                403, "SIN_PERMISO");
    }

    @Test
    void rechazaMedico() throws Exception {

        comprobarError(peticion(
                "/estadisticas/globales",
                "GET", "medico", "MEDICO"),
                403, "SIN_PERMISO");
    }

    @Test
    void rechazaPersonalAdministrativo() throws Exception {

        comprobarError(peticion(
                "/estadisticas/globales",
                "GET", "administrativo",
                "PERSONAL_ADMINISTRATIVO"),
                403, "SIN_PERMISO");
    }

    @Test
    void rechazaPeticionSinUsuario() throws Exception {

        comprobarError(peticion(
                "/estadisticas/globales",
                "GET", null, "ADMINISTRADOR"),
                403, "SIN_PERMISO");
    }

    @Test
    void rechazaUsuarioVacio() throws Exception {

        comprobarError(peticion(
                "/estadisticas/globales",
                "GET", "", "ADMINISTRADOR"),
                403, "SIN_PERMISO");
    }

    @Test
    void rechazaPeticionSinRol() throws Exception {

        comprobarError(peticion(
                "/estadisticas/globales",
                "GET", "admin", null),
                403, "SIN_PERMISO");
    }

    @Test
    void rechazaRolDesconocido() throws Exception {

        comprobarError(peticion(
                "/estadisticas/globales",
                "GET", "admin", "DESCONOCIDO"),
                403, "SIN_PERMISO");
    }

    @Test
    void rechazaPeticionSinCabeceras() throws Exception {

        comprobarError(peticion(
                "/estadisticas/globales",
                "GET", null, null),
                403, "SIN_PERMISO");
    }

    @Test
    void rechazaParametrosDesconocidos() throws Exception {

        comprobarError(peticion(
                "/estadisticas/globales?tipo=otro",
                "GET", "admin", "ADMINISTRADOR"),
                400, "DATOS_INVALIDOS");
    }

    @Test
    void rechazaFiltrosTemporales() throws Exception {

        comprobarError(peticion(
                "/estadisticas/globales?desde=2026-01-01",
                "GET", "admin", "ADMINISTRADOR"),
                400, "DATOS_INVALIDOS");
    }

    @Test
    void rechazaRutaIncorrecta() throws Exception {

        comprobarError(peticion(
                "/estadisticas/globales/otra",
                "GET", "admin", "ADMINISTRADOR"),
                404, "NO_ENCONTRADO");
    }

    @Test
    void rechazaMetodoPost() throws Exception {

        var respuesta = peticion(
                "/estadisticas/globales",
                "POST", "admin", "ADMINISTRADOR");

        comprobarError(respuesta,
                405, "METODO_NO_PERMITIDO");

        assertEquals("GET", respuesta.headers()
                .firstValue("Allow").orElse(""));
    }

    @Test
    void rechazaMetodoPut() throws Exception {

        comprobarError(peticion(
                "/estadisticas/globales",
                "PUT", "admin", "ADMINISTRADOR"),
                405, "METODO_NO_PERMITIDO");
    }

    @Test
    void rechazaMetodoDelete() throws Exception {

        comprobarError(peticion(
                "/estadisticas/globales",
                "DELETE", "admin", "ADMINISTRADOR"),
                405, "METODO_NO_PERMITIDO");
    }

    @Test
    void gestionaErroresInternos() throws Exception {

        servidor.stop(0);

        iniciarServidor(usuario -> {
            throw new IllegalStateException("Error de prueba");
        });

        comprobarError(peticion(
                "/estadisticas/globales",
                "GET", "admin", "ADMINISTRADOR"),
                500, "ERROR_INTERNO");
    }

    @Test
    void gestionaPermisoDenegadoPorServicio() throws Exception {

        servidor.stop(0);

        iniciarServidor(usuario -> {
            throw new SinPermisoException("Acceso denegado");
        });

        comprobarError(peticion(
                "/estadisticas/globales",
                "GET", "admin", "ADMINISTRADOR"),
                403, "SIN_PERMISO");
    }
}