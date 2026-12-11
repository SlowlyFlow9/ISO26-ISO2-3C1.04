package reporte;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import com.sun.net.httpserver.HttpServer;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import paciente.Rol;
import paciente.ServicioNoDisponibleException;
import paciente.SinPermisoException;
import paciente.Usuario;

class CancelacionesServiceHttpTest {

    private HttpServer servidor;
    private CancelacionesServiceHttp servicio;

    private int estado = 200;

    private String cuerpo;

    private volatile String metodo;
    private volatile String consulta;
    private volatile String nombre;
    private volatile String rol;

    private final Usuario administrativo =
            new Usuario(
                    "aitana", Rol.PERSONAL_ADMINISTRATIVO);

    private final LocalDate desde =
            LocalDate.of(2026, 12, 1);

    private final LocalDate hasta =
            LocalDate.of(2026, 12, 9);

    @BeforeEach
    void preparar() throws IOException {

        cuerpo = """
                {
                    "desde": "2026-12-01",
                    "hasta": "2026-12-09",
                    "totalCancelaciones": 3,
                    "detalle": [
                        {"fecha": "2026-12-01", "cancelaciones": 2},
                        {"fecha": "2026-12-09", "cancelaciones": 1}
                    ]
                }
                """;

        servidor = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0);

        servidor.createContext(
                "/reportes/cancelaciones", exchange -> {

                    metodo = exchange.getRequestMethod();

                    consulta =
                            exchange.getRequestURI().getQuery();

                    nombre = exchange.getRequestHeaders()
                            .getFirst("X-Usuario");

                    rol = exchange.getRequestHeaders()
                            .getFirst("X-Rol");

                    byte[] bytes = cuerpo.getBytes(
                            StandardCharsets.UTF_8);

                    exchange.getResponseHeaders().set(
                            "Content-Type", "application/json");

                    exchange.sendResponseHeaders(
                            estado, bytes.length);

                    try (var salida = exchange.getResponseBody()) {

                        salida.write(bytes);

                    } finally {

                        exchange.close();
                    }
                });

        servidor.start();

        servicio = new CancelacionesServiceHttp(
                "http://127.0.0.1:"
                + servidor.getAddress().getPort());
    }

    @AfterEach
    void cerrar() {

        if (servidor != null) {
            servidor.stop(0);
        }
    }

    @Test
    void generaInformeCorrectamente() throws Exception {

        InformeCancelaciones informe = servicio.generar(
                administrativo, desde, hasta);

        assertEquals(3L, informe.totalCancelaciones());
        assertEquals(2, informe.detalle().size());

        assertEquals("2026-12-01",
                informe.detalle().get(0).fecha());

        assertEquals(2L,
                informe.detalle().get(0).cancelaciones());
    }

    @Test
    void utilizaMetodoYParametrosCorrectos() throws Exception {

        servicio.generar(administrativo, desde, hasta);

        assertEquals("GET", metodo);

        assertEquals(
                "desde=2026-12-01&hasta=2026-12-09",
                consulta);
    }

    @Test
    void enviaIdentificacionDelUsuario() throws Exception {

        servicio.generar(administrativo, desde, hasta);

        assertEquals("aitana", nombre);
        assertEquals("PERSONAL_ADMINISTRATIVO", rol);
    }

    @Test
    void admiteUrlConBarraFinal() throws Exception {

        servicio = new CancelacionesServiceHttp(
                "http://127.0.0.1:"
                + servidor.getAddress().getPort() + "/");

        assertEquals(3L,
                servicio.generar(administrativo, desde, hasta)
                        .totalCancelaciones());
    }

    @Test
    void devuelveInformeVacio() throws Exception {

        cuerpo = """
                {
                    "desde": "2026-12-01",
                    "hasta": "2026-12-09",
                    "totalCancelaciones": 0,
                    "detalle": []
                }
                """;

        InformeCancelaciones informe = servicio.generar(
                administrativo, desde, hasta);

        assertEquals(0L, informe.totalCancelaciones());
        assertTrue(informe.detalle().isEmpty());
    }

    @Test
    void rechazaUrlNula() {

        assertThrows(IllegalArgumentException.class,
                () -> new CancelacionesServiceHttp(null));
    }

    @Test
    void rechazaUrlVacia() {

        assertThrows(IllegalArgumentException.class,
                () -> new CancelacionesServiceHttp(" "));
    }

    @Test
    void rechazaPeriodoIncorrecto() {

        assertThrows(IllegalArgumentException.class,
                () -> servicio.generar(
                        administrativo, hasta, desde));

        assertNull(metodo);
    }

    @Test
    void rechazaUsuarioNulo() {

        assertThrows(SinPermisoException.class,
                () -> servicio.generar(null, desde, hasta));

        assertNull(metodo);
    }

    @Test
    void trataError400() {

        estado = 400;
        cuerpo = """
                {"mensaje":"Periodo incorrecto"}
                """;

        IllegalArgumentException error =
                assertThrows(IllegalArgumentException.class,
                        () -> servicio.generar(
                                administrativo, desde, hasta));

        assertEquals("Periodo incorrecto", error.getMessage());
    }

    @Test
    void trataError403() {

        estado = 403;
        cuerpo = """
                {"mensaje":"Acceso denegado"}
                """;

        SinPermisoException error =
                assertThrows(SinPermisoException.class,
                        () -> servicio.generar(
                                administrativo, desde, hasta));

        assertEquals("Acceso denegado", error.getMessage());
    }

    @Test
    void trataError404() {

        estado = 404;
        cuerpo = "{}";

        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.generar(
                        administrativo, desde, hasta));
    }

    @Test
    void trataError500() {

        estado = 500;
        cuerpo = """
                {"mensaje":"Error interno"}
                """;

        ServicioNoDisponibleException error =
                assertThrows(ServicioNoDisponibleException.class,
                        () -> servicio.generar(
                                administrativo, desde, hasta));

        assertEquals("Error interno", error.getMessage());
    }

    @Test
    void trataRespuestaDeErrorNoJson() {

        estado = 500;
        cuerpo = "Error del servidor";

        ServicioNoDisponibleException error =
                assertThrows(ServicioNoDisponibleException.class,
                        () -> servicio.generar(
                                administrativo, desde, hasta));

        assertEquals("Error HTTP 500", error.getMessage());
    }

    @Test
    void rechazaJsonIncorrecto() {

        cuerpo = "respuesta incorrecta";

        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.generar(
                        administrativo, desde, hasta));
    }

    @Test
    void rechazaInformeNulo() {

        cuerpo = "null";

        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.generar(
                        administrativo, desde, hasta));
    }

    @Test
    void rechazaPeriodoDistintoAlSolicitado() {

        cuerpo = cuerpo.replace(
                "\"desde\": \"2026-12-01\"",
                "\"desde\": \"2026-11-01\"");

        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.generar(
                        administrativo, desde, hasta));
    }

    @Test
    void rechazaTotalIncorrecto() {

        cuerpo = cuerpo.replace(
                "\"totalCancelaciones\": 3",
                "\"totalCancelaciones\": 8");

        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.generar(
                        administrativo, desde, hasta));
    }

    @Test
    void rechazaTotalNegativo() {

        cuerpo = cuerpo.replace(
                "\"totalCancelaciones\": 3",
                "\"totalCancelaciones\": -3");

        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.generar(
                        administrativo, desde, hasta));
    }

    @Test
    void rechazaFechaFueraDelPeriodo() {

        cuerpo = cuerpo.replace(
                "\"fecha\": \"2026-12-09\"",
                "\"fecha\": \"2026-12-10\"");

        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.generar(
                        administrativo, desde, hasta));
    }

    @Test
    void rechazaFechasDuplicadas() {

        cuerpo = cuerpo.replace(
                "\"fecha\": \"2026-12-09\"",
                "\"fecha\": \"2026-12-01\"");

        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.generar(
                        administrativo, desde, hasta));
    }

    @Test
    void rechazaCantidadNegativaEnDetalle() {

        cuerpo = cuerpo.replace(
                "\"cancelaciones\": 2",
                "\"cancelaciones\": -2");

        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.generar(
                        administrativo, desde, hasta));
    }

    @Test
    void rechazaFaltaDeDetalle() {

        cuerpo = """
                {
                    "desde": "2026-12-01",
                    "hasta": "2026-12-09",
                    "totalCancelaciones": 0
                }
                """;

        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.generar(
                        administrativo, desde, hasta));
    }

    @Test
    void rechazaFaltaDeTotal() {

        cuerpo = """
                {
                    "desde": "2026-12-01",
                    "hasta": "2026-12-09",
                    "detalle": []
                }
                """;

        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.generar(
                        administrativo, desde, hasta));
    }

    @Test
    void trataServidorNoDisponible() {

        servidor.stop(0);
        servidor = null;

        assertThrows(ServicioNoDisponibleException.class,
                () -> servicio.generar(
                        administrativo, desde, hasta));
    }
}