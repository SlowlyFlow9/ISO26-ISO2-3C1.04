package integracion;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.AtomicInteger;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.google.gson.Gson;
import com.sun.net.httpserver.HttpServer;

import imagen.DatosCreacionImagen;
import imagen.ImagenPrueba;
import imagen.ImagenesRepositorioMemoria;
import paciente.Rol;
import paciente.Usuario;
import paciente.SinPermisoException;
import solicitud.EstadoSolicitud;
import solicitud.Prioridad;
import solicitud.SolicitudPrueba;
import solicitud.SolicitudesRepositorioMemoria;

class IntercambioRisTest {

    private static final Gson GSON = new Gson();

    private HttpServer servidor;
    private HttpServer ris;

    private SistemasHospitalariosRepositorioMemoria sistemas;
    private SolicitudesRepositorioMemoria solicitudes;
    private ImagenesRepositorioMemoria imagenes;

    private IntercambioRisService servicio;

    private AtomicReference<String> estudioRemoto;
    private AtomicInteger estadoRis;

    private final Usuario admin =
            new Usuario("admin", Rol.ADMINISTRADOR);

    private final Usuario paciente =
            new Usuario("paciente", Rol.PACIENTE);

    private String urlRis;
    private String contenidoImagen;

    @BeforeEach
    void preparar() throws Exception {

        sistemas = new SistemasHospitalariosRepositorioMemoria();
        solicitudes = new SolicitudesRepositorioMemoria();
        imagenes = new ImagenesRepositorioMemoria();

        estudioRemoto = new AtomicReference<>();
        estadoRis = new AtomicInteger(200);

        var salida = new ByteArrayOutputStream();

        ImageIO.write(new BufferedImage(
                2, 2, BufferedImage.TYPE_INT_RGB), "png", salida);

        contenidoImagen = Base64.getEncoder()
                .encodeToString(salida.toByteArray());

        solicitudes.guardar(new SolicitudPrueba(
                1L, 7L, 9L, 3L,
                "Prueba", "Justificación",
                Prioridad.ORDINARIA,
                LocalDateTime.now(),
                EstadoSolicitud.REALIZADA));

        ris = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0);

        ris.createContext("/estudios/1", exchange -> {

            try {
                if (estadoRis.get() != 200) {
                    exchange.sendResponseHeaders(
                            estadoRis.get(), -1);
                    return;
                }

                if ("PUT".equals(exchange.getRequestMethod())) {

                    estudioRemoto.set(new String(
                            exchange.getRequestBody().readAllBytes(),
                            StandardCharsets.UTF_8));

                    exchange.sendResponseHeaders(204, -1);

                } else {

                    String cuerpo = estudioRemoto.get();

                    byte[] respuesta = cuerpo.getBytes(
                            StandardCharsets.UTF_8);

                    exchange.getResponseHeaders().set(
                            "Content-Type", "application/json");

                    exchange.sendResponseHeaders(200,
                            respuesta.length);

                    exchange.getResponseBody().write(respuesta);
                }
            } finally {
                exchange.close();
            }
        });

        ris.start();

        urlRis = "http://127.0.0.1:"
                + ris.getAddress().getPort();

        sistemas.guardar(new SistemaHospitalario(
                1, "RIS prueba", "RIS", urlRis, true));

        estudioRemoto.set(GSON.toJson(new EstudioRis(
                1, 7, 3, List.of())));

        servicio = new IntercambioRisService(
                sistemas, solicitudes,
                imagenes, new RisClienteHttp());

        servidor = HttpServer.create(
                new InetSocketAddress("127.0.0.1", 0), 0);

        IntercambioRisServidorHttp.registrar(
                servidor, servicio);

        servidor.start();
    }

    @AfterEach
    void cerrar() {
        if (servidor != null) {
            servidor.stop(0);
        }

        if (ris != null) {
            ris.stop(0);
        }
    }

    private DatosCreacionImagen imagen(String nombre) {
        return new DatosCreacionImagen(
                1, nombre, "image/png", contenidoImagen);
    }

    private HttpResponse<String> pedir(
            String ruta, String metodo, String rol, String cuerpo)
            throws Exception {

        var peticion = HttpRequest.newBuilder(
                URI.create("http://127.0.0.1:"
                        + servidor.getAddress().getPort() + ruta))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/json")
                .header("X-Usuario", "usuario-prueba");

        if (rol != null) {
            peticion.header("X-Rol", rol);
        }

        peticion.method(metodo, cuerpo == null
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(cuerpo));

        return HttpClient.newHttpClient().send(
                peticion.build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private String datos() {
        return "{\"sistemaId\":1,\"solicitudId\":1}";
    }

    @Test
    void enviaEstudioConImagen() throws Exception {

        imagenes.guardar(new ImagenPrueba(
                0, 1, "radiografia.png", "image/png",
                contenidoImagen, 9, LocalDateTime.now()));

        var respuesta = servicio.enviar(admin, 1, 1);

        assertEquals("ENVIO", respuesta.operacion());
        assertEquals(1, respuesta.imagenes());

        EstudioRis estudio = GSON.fromJson(
                estudioRemoto.get(), EstudioRis.class);

        assertEquals(1, estudio.solicitudId());
        assertEquals(7, estudio.pacienteId());
        assertEquals(3, estudio.tipoPruebaId());
        assertEquals(1, estudio.imagenes().size());
        assertEquals(contenidoImagen,
                estudio.imagenes().get(0).contenido());
    }

    @Test
    void recibeImagenSinDuplicarla() throws Exception {

        estudioRemoto.set(GSON.toJson(new EstudioRis(
                1, 7, 3, List.of(imagen("recibida.png")))));

        var primera = servicio.recibir(admin, 1, 1);

        assertEquals("RECEPCION", primera.operacion());
        assertEquals(1, primera.imagenes());
        assertEquals(1, imagenes.listarPorSolicitud(1).size());

        var guardada = imagenes.listarPorSolicitud(1).get(0);

        assertEquals("recibida.png", guardada.nombre());
        assertEquals(contenidoImagen, guardada.contenido());

        var segunda = servicio.recibir(admin, 1, 1);

        assertEquals(0, segunda.imagenes());
        assertEquals(1, imagenes.listarPorSolicitud(1).size());
    }

    @Test
    void intercambiaEstudioSinImagenes() throws Exception {
        assertEquals(0, servicio.enviar(admin, 1, 1).imagenes());
        assertEquals(0, servicio.recibir(admin, 1, 1).imagenes());
    }

    @Test
    void rechazaUsuariosSinPermiso() {

        assertThrows(SinPermisoException.class,
                () -> servicio.enviar(paciente, 1, 1));

        assertThrows(SinPermisoException.class,
                () -> servicio.recibir(paciente, 1, 1));

        assertThrows(SinPermisoException.class,
                () -> servicio.recibir(null, 1, 1));
    }

    @Test
    void rechazaIdentificadoresIncorrectos() {

        assertEquals(400, assertThrows(RisException.class,
                () -> servicio.enviar(admin, 0, 1)).getEstado());

        assertEquals(400, assertThrows(RisException.class,
                () -> servicio.enviar(admin, 1, -1)).getEstado());

        assertEquals(404, assertThrows(RisException.class,
                () -> servicio.enviar(admin, 99, 1)).getEstado());

        assertEquals(404, assertThrows(RisException.class,
                () -> servicio.recibir(admin, 1, 99)).getEstado());
    }

    @Test
    void rechazaSistemasInactivosODeOtroTipo() {

        sistemas.guardar(new SistemaHospitalario(
                2, "RIS inactivo", "RIS", urlRis, false));

        sistemas.guardar(new SistemaHospitalario(
                3, "HCE", "HCE", urlRis, true));

        assertEquals(400, assertThrows(RisException.class,
                () -> servicio.enviar(admin, 2, 1)).getEstado());

        assertEquals(400, assertThrows(RisException.class,
                () -> servicio.recibir(admin, 3, 1)).getEstado());
    }

    @Test
    void rechazaConexionHospitalariaReal() {

        sistemas.guardar(new SistemaHospitalario(
                2, "RIS externo", "RIS",
                "https://ris.example.org", true));

        assertEquals(400, assertThrows(RisException.class,
                () -> servicio.enviar(admin, 2, 1)).getEstado());
    }

    @Test
    void rechazaEstudioDeOtroPaciente() {

        estudioRemoto.set(GSON.toJson(new EstudioRis(
                1, 999, 3, List.of(imagen("imagen.png")))));

        assertEquals(502, assertThrows(RisException.class,
                () -> servicio.recibir(admin, 1, 1)).getEstado());

        assertTrue(imagenes.listarPorSolicitud(1).isEmpty());
    }

    @Test
    void rechazaEstudioConImagenInvalidaSinGuardarNinguna() {

        estudioRemoto.set(GSON.toJson(new EstudioRis(
                1, 7, 3, List.of(
                        imagen("correcta.png"),
                        new DatosCreacionImagen(
                                1, "incorrecta.png",
                                "image/png", "invalida")))));

        assertEquals(502, assertThrows(RisException.class,
                () -> servicio.recibir(admin, 1, 1)).getEstado());

        assertTrue(imagenes.listarPorSolicitud(1).isEmpty());
    }

    @Test
    void rechazaImagenDeOtraSolicitud() {

        estudioRemoto.set(GSON.toJson(new EstudioRis(
                1, 7, 3, List.of(new DatosCreacionImagen(
                        2, "imagen.png", "image/png",
                        contenidoImagen)))));

        assertEquals(502, assertThrows(RisException.class,
                () -> servicio.recibir(admin, 1, 1)).getEstado());
    }

    @Test
    void rechazaRespuestaInvalida() {

        estudioRemoto.set("{");

        assertEquals(502, assertThrows(RisException.class,
                () -> servicio.recibir(admin, 1, 1)).getEstado());

        estudioRemoto.set("null");

        assertEquals(502, assertThrows(RisException.class,
                () -> servicio.recibir(admin, 1, 1)).getEstado());
    }

    @Test
    void gestionaErrorDelRis() {

        estadoRis.set(500);

        assertEquals(502, assertThrows(RisException.class,
                () -> servicio.enviar(admin, 1, 1)).getEstado());

        assertEquals(502, assertThrows(RisException.class,
                () -> servicio.recibir(admin, 1, 1)).getEstado());
    }

    @Test
    void gestionaRisNoDisponible() {

        ris.stop(0);
        ris = null;

        assertEquals(502, assertThrows(RisException.class,
                () -> servicio.recibir(admin, 1, 1)).getEstado());
    }

    @Test
    void compruebaRutasHttp() throws Exception {

        var envio = pedir("/ris/enviar", "POST",
                "ADMINISTRADOR", datos());

        assertEquals(200, envio.statusCode());
        assertTrue(envio.body().contains("ENVIO"));

        estudioRemoto.set(GSON.toJson(new EstudioRis(
                1, 7, 3, List.of(imagen("remota.png")))));

        var recepcion = pedir("/ris/recibir", "POST",
                "ADMINISTRADOR", datos());

        assertEquals(200, recepcion.statusCode());
        assertTrue(recepcion.body().contains("RECEPCION"));

        assertEquals(1, imagenes.listarPorSolicitud(1).size());
    }

    @Test
    void compruebaErroresHttp() throws Exception {

        assertEquals(403, pedir("/ris/enviar", "POST",
                "MEDICO", datos()).statusCode());

        assertEquals(403, pedir("/ris/recibir", "POST",
                null, datos()).statusCode());

        assertEquals(400, pedir("/ris/enviar", "POST",
                "ADMINISTRADOR", "{").statusCode());

        assertEquals(400, pedir("/ris/enviar", "POST",
                "ADMINISTRADOR", "null").statusCode());

        assertEquals(404, pedir("/ris/enviar", "POST",
                "ADMINISTRADOR",
                "{\"sistemaId\":99,\"solicitudId\":1}")
                .statusCode());

        assertEquals(405, pedir("/ris/enviar", "GET",
                "ADMINISTRADOR", null).statusCode());

        assertEquals(404, pedir("/ris/otra", "POST",
                "ADMINISTRADOR", datos()).statusCode());

        estadoRis.set(500);

        assertEquals(502, pedir("/ris/recibir", "POST",
                "ADMINISTRADOR", datos()).statusCode());
    }
}
