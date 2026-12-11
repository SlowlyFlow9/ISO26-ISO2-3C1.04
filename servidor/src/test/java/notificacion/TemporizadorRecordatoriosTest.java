package notificacion;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDateTime;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;

import cita.Cita;
import cita.CitasRepositorioMemoria;
import cita.EstadoCita;
import cita.IdentidadPacienteMemoria;
import paciente.PacientesRepositorioMemoria;
import paciente.PacientesServiceImpl;
import paciente.PacientesServidorHttp;

/**
 * CU49 - Servidor: temporizador de los recordatorios automáticos e integración con las notificaciones
 * de CU05 (D-047, D-070 y D-075).
 */
class TemporizadorRecordatoriosTest {

    private static final LocalDateTime AHORA = LocalDateTime.of(2026, 12, 10, 12, 0);

    private TemporizadorRecordatorios temporizador;
    private HttpServer servidor;

    @AfterEach
    void tearDown() {
        if (temporizador != null) {
            temporizador.close();
        }
        if (servidor != null) {
            servidor.stop(0);
        }
    }

    // ---- Temporizador ----

    @Test
    @DisplayName("Al iniciarse ejecuta el servicio enseguida, con la hora del reloj, y queda en marcha")
    void iniciarEjecutaEnseguida() throws InterruptedException {
        // Preparar
        CountDownLatch ejecutado = new CountDownLatch(1);
        LocalDateTime[] recibida = new LocalDateTime[1];
        temporizador = new TemporizadorRecordatorios(ahora -> {
            recibida[0] = ahora;
            ejecutado.countDown();
            return 1;
        }, () -> AHORA);
        // Ejecutar
        temporizador.iniciar();
        // Comprobar
        assertAll(
                () -> assertTrue(ejecutado.await(3, TimeUnit.SECONDS)),
                () -> assertEquals(AHORA, recibida[0]),
                () -> assertTrue(temporizador.enMarcha()));
    }

    @Test
    @DisplayName("Iniciarlo dos veces no crea un segundo temporizador")
    void iniciarDosVeces() throws InterruptedException {
        // Preparar
        AtomicInteger ejecuciones = new AtomicInteger();
        CountDownLatch primera = new CountDownLatch(1);
        temporizador = new TemporizadorRecordatorios(ahora -> {
            ejecuciones.incrementAndGet();
            primera.countDown();
            return 0;
        }, () -> AHORA);
        // Ejecutar
        temporizador.iniciar();
        temporizador.iniciar();
        primera.await(3, TimeUnit.SECONDS);
        Thread.sleep(200);
        // Comprobar: el periodo es de una hora, así que solo hay una ejecución
        assertEquals(1, ejecuciones.get());
    }

    @Test
    @DisplayName("Al cerrarlo deja de estar en marcha, y cerrarlo sin haberlo iniciado no falla")
    void cerrar() {
        // Preparar
        temporizador = new TemporizadorRecordatorios(ahora -> 0, () -> AHORA);
        boolean antes = temporizador.enMarcha();
        temporizador.iniciar();
        // Ejecutar
        temporizador.close();
        // Comprobar
        assertAll(
                () -> assertFalse(antes),
                () -> assertFalse(temporizador.enMarcha()));
        temporizador.close();
    }

    @Test
    @DisplayName("Si una ejecución falla se ignora, para que las siguientes sigan produciéndose")
    void fallaUnaEjecucion() {
        // Preparar
        temporizador = new TemporizadorRecordatorios(ahora -> {
            throw new IllegalStateException("Fallo inesperado");
        }, () -> AHORA);
        // Ejecutar y comprobar
        assertEquals(0, temporizador.ejecutar());
    }

    @Test
    @DisplayName("El temporizador se ejecuta cada 60 minutos y exige un servicio y un reloj")
    void periodoYObligatorios() {
        assertAll(
                () -> assertEquals(60, TemporizadorRecordatorios.PERIODO_MINUTOS),
                () -> assertThrows(IllegalArgumentException.class, () -> new TemporizadorRecordatorios(null)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> new TemporizadorRecordatorios(ahora -> 0, null)),
                () -> assertFalse(new TemporizadorRecordatorios(ahora -> 0).enMarcha()));
    }

    // ---- Integración con CU05 ----

    @Test
    @DisplayName("El paciente ve su recordatorio en GET /notificaciones de CU05, y otro paciente no")
    void recordatorioEnNotificaciones() throws Exception {
        // Preparar: una cita del paciente 10 dentro de 3 horas
        CitasRepositorioMemoria citas = new CitasRepositorioMemoria();
        Cita cita = new Cita();
        cita.setPacienteId(10);
        cita.setFechaHora(AHORA.plusHours(3));
        cita.setEstado(EstadoCita.PROGRAMADA);
        citas.guardar(cita);
        NotificacionesRepositorioMemoria notificaciones = new NotificacionesRepositorioMemoria();
        IdentidadPacienteMemoria identidad = new IdentidadPacienteMemoria();
        identidad.vincular("ana", 10L);
        identidad.vincular("luis", 20L);
        servidor = PacientesServidorHttp.iniciar(new PacientesServiceImpl(new PacientesRepositorioMemoria()), 0);
        NotificacionesServidorHttp.registrar(servidor, new NotificacionesServiceImpl(notificaciones, identidad));
        temporizador = new TemporizadorRecordatorios(
                new RecordatoriosServiceImpl(citas, notificaciones, new RecordatoriosRepositorioMemoria()), () -> AHORA);
        // Ejecutar
        int creados = temporizador.ejecutar();
        HttpResponse<String> ana = pedir("ana");
        HttpResponse<String> luis = pedir("luis");
        // Comprobar
        assertAll(
                () -> assertEquals(1, creados),
                () -> assertEquals(200, ana.statusCode()),
                () -> assertTrue(ana.body().contains("\"titulo\":\"Recordatorio de cita\"")),
                () -> assertTrue(ana.body().contains("\"mensaje\":\"Tiene una cita el 10/12/2026 a las 15:00.\"")),
                () -> assertTrue(ana.body().contains("\"leida\":false")),
                () -> assertEquals("[]", luis.body()));
    }

    private HttpResponse<String> pedir(String usuario) throws Exception {
        return HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create(
                "http://127.0.0.1:" + servidor.getAddress().getPort() + "/notificaciones"))
                .header("X-Usuario", usuario).header("X-Rol", "PACIENTE").build(),
                HttpResponse.BodyHandlers.ofString());
    }
}
