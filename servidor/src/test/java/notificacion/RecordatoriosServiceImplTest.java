package notificacion;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import cita.Cita;
import cita.CitasRepositorioMemoria;
import cita.EstadoCita;

/**
 * CU49 - Servidor: reglas de los recordatorios automáticos (D-073).
 *
 * Diseño de los casos (clases de equivalencia, valores límite y conjetura de errores):
 * | Dato            | Recibe recordatorio                   | No recibe recordatorio                         |
 * | estado          | PROGRAMADA, CONFIRMADA                | CANCELADA, REALIZADA                           |
 * | fecha de la cita| después de ahora y hasta ahora + 24 h | antes de ahora, justo ahora, después de 24 h   |
 * | cita            | con id y fecha                        | sin fecha; ya avisada                          |
 * Valores límite de la fecha: ahora (no), ahora + 1 minuto (sí), ahora + 24 h (sí) y ahora + 24 h + 1 minuto (no).
 * Conjetura de errores: varias ejecuciones seguidas (sin duplicados), varios pacientes y ventana que avanza.
 */
class RecordatoriosServiceImplTest {

    private static final LocalDateTime AHORA = LocalDateTime.of(2026, 12, 10, 12, 0);

    private CitasRepositorioMemoria citas;
    private NotificacionesRepositorioMemoria notificaciones;
    private RecordatoriosRepositorioMemoria recordatorios;
    private RecordatoriosServiceImpl servicio;

    @BeforeEach
    void setUp() {
        citas = new CitasRepositorioMemoria();
        notificaciones = new NotificacionesRepositorioMemoria();
        recordatorios = new RecordatoriosRepositorioMemoria();
        servicio = new RecordatoriosServiceImpl(citas, notificaciones, recordatorios);
    }

    private Cita cita(long pacienteId, LocalDateTime fechaHora, EstadoCita estado) {
        Cita cita = new Cita();
        cita.setPacienteId(pacienteId);
        cita.setMedicoId(1);
        cita.setTipoPruebaId(3);
        cita.setFechaHora(fechaHora);
        cita.setEstado(estado);
        return citas.guardar(cita);
    }

    // ---- Qué citas reciben recordatorio ----

    @ParameterizedTest(name = "{0}")
    @EnumSource(value = EstadoCita.class, names = {"PROGRAMADA", "CONFIRMADA"})
    @DisplayName("Una cita programada o confirmada en las próximas 24 horas recibe recordatorio")
    void estadosVigentes(EstadoCita estado) {
        // Preparar
        cita(10, AHORA.plusHours(3), estado);
        // Ejecutar
        int creados = servicio.generarRecordatorios(AHORA);
        // Comprobar
        assertAll(
                () -> assertEquals(1, creados),
                () -> assertEquals(1, notificaciones.listarPorPaciente(10).size()));
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(value = EstadoCita.class, names = {"CANCELADA", "REALIZADA"})
    @DisplayName("Una cita cancelada o realizada no recibe recordatorio")
    void estadosNoVigentes(EstadoCita estado) {
        // Preparar
        cita(10, AHORA.plusHours(3), estado);
        // Ejecutar y comprobar
        assertAll(
                () -> assertEquals(0, servicio.generarRecordatorios(AHORA)),
                () -> assertTrue(notificaciones.listarPorPaciente(10).isEmpty()));
    }

    @ParameterizedTest(name = "cita a {0} minutos de ahora -> recordatorio: {1}")
    @CsvSource({
        "-60,  false",
        "0,    false",
        "1,    true",
        "720,  true",
        "1440, true",
        "1441, false",
        "4320, false"
    })
    @DisplayName("Solo las citas entre ahora (excluido) y ahora + 24 horas (incluido) reciben recordatorio (valores límite)")
    void ventanaDe24Horas(long minutos, boolean esperado) {
        // Preparar
        cita(10, AHORA.plusMinutes(minutos), EstadoCita.PROGRAMADA);
        // Ejecutar y comprobar
        assertEquals(esperado ? 1 : 0, servicio.generarRecordatorios(AHORA));
    }

    @Test
    @DisplayName("Una cita sin fecha no recibe recordatorio")
    void citaSinFecha() {
        // Preparar
        cita(10, null, EstadoCita.PROGRAMADA);
        // Ejecutar y comprobar
        assertEquals(0, servicio.generarRecordatorios(AHORA));
    }

    // ---- Contenido del recordatorio ----

    @Test
    @DisplayName("El recordatorio es una notificación no leída del paciente, con la fecha y la hora y sin datos clínicos")
    void contenido() {
        // Preparar
        Cita cita = cita(10, LocalDateTime.of(2026, 12, 11, 9, 5), EstadoCita.CONFIRMADA);
        // Ejecutar
        servicio.generarRecordatorios(AHORA);
        // Comprobar
        Notificacion recordatorio = notificaciones.listarPorPaciente(10).get(0);
        assertAll(
                () -> assertEquals(10, recordatorio.pacienteId()),
                () -> assertEquals("Recordatorio de cita", recordatorio.titulo()),
                () -> assertEquals("Tiene una cita el 11/12/2026 a las 09:05.", recordatorio.mensaje()),
                () -> assertEquals(AHORA, recordatorio.fechaHora()),
                () -> assertFalse(recordatorio.leida()),
                () -> assertTrue(recordatorio.id() > 0),
                () -> assertFalse(recordatorio.mensaje().contains(String.valueOf(cita.getTipoPruebaId()))));
    }

    @Test
    @DisplayName("Cada paciente recibe solo los recordatorios de sus citas, con ids distintos")
    void variosPacientes() {
        // Preparar
        cita(10, AHORA.plusHours(2), EstadoCita.PROGRAMADA);
        cita(10, AHORA.plusHours(5), EstadoCita.CONFIRMADA);
        cita(20, AHORA.plusHours(1), EstadoCita.PROGRAMADA);
        // Ejecutar
        int creados = servicio.generarRecordatorios(AHORA);
        // Comprobar
        List<Long> idsPaciente10 = notificaciones.listarPorPaciente(10).stream().map(Notificacion::id).toList();
        assertAll(
                () -> assertEquals(3, creados),
                () -> assertEquals(2, idsPaciente10.size()),
                () -> assertEquals(1, notificaciones.listarPorPaciente(20).size()),
                () -> assertFalse(idsPaciente10.contains(notificaciones.listarPorPaciente(20).get(0).id())));
    }

    // ---- Sin duplicados ----

    @Test
    @DisplayName("Al ejecutarse varias veces cada cita recibe un solo recordatorio")
    void sinDuplicados() {
        // Preparar
        Cita cita = cita(10, AHORA.plusHours(3), EstadoCita.PROGRAMADA);
        // Ejecutar
        int primera = servicio.generarRecordatorios(AHORA);
        int segunda = servicio.generarRecordatorios(AHORA.plusMinutes(30));
        int tercera = servicio.generarRecordatorios(AHORA.plusHours(1));
        // Comprobar
        assertAll(
                () -> assertEquals(1, primera),
                () -> assertEquals(0, segunda),
                () -> assertEquals(0, tercera),
                () -> assertEquals(1, notificaciones.listarPorPaciente(10).size()),
                () -> assertTrue(recordatorios.avisada(cita.getId())));
    }

    @Test
    @DisplayName("Cuando la ventana avanza, una cita que antes quedaba fuera recibe su recordatorio")
    void ventanaQueAvanza() {
        // Preparar
        cita(10, AHORA.plusHours(30), EstadoCita.PROGRAMADA);
        // Ejecutar
        int antes = servicio.generarRecordatorios(AHORA);
        int despues = servicio.generarRecordatorios(AHORA.plusHours(6));
        // Comprobar
        assertAll(
                () -> assertEquals(0, antes),
                () -> assertEquals(1, despues));
    }

    @Test
    @DisplayName("Una cita cancelada después de recibir el recordatorio no recibe otro")
    void canceladaDespues() {
        // Preparar
        Cita cita = cita(10, AHORA.plusHours(3), EstadoCita.PROGRAMADA);
        servicio.generarRecordatorios(AHORA);
        cita.setEstado(EstadoCita.CANCELADA);
        citas.guardar(cita);
        // Ejecutar y comprobar
        assertAll(
                () -> assertEquals(0, servicio.generarRecordatorios(AHORA.plusHours(1))),
                () -> assertEquals(1, notificaciones.listarPorPaciente(10).size()));
    }

    // ---- Datos obligatorios ----

    @Test
    @DisplayName("Sin la fecha actual no se puede generar")
    void sinFechaActual() {
        // Ejecutar
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> servicio.generarRecordatorios(null));
        // Comprobar
        assertEquals("La fecha actual es obligatoria", e.getMessage());
    }

    @Test
    @DisplayName("El servicio exige sus tres repositorios")
    void repositoriosObligatorios() {
        assertAll(
                () -> assertThrows(IllegalArgumentException.class,
                        () -> new RecordatoriosServiceImpl(null, notificaciones, recordatorios)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> new RecordatoriosServiceImpl(citas, null, recordatorios)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> new RecordatoriosServiceImpl(citas, notificaciones, null)));
    }

    @Test
    @DisplayName("La antelación es de 24 horas y el mensaje usa el formato dd/MM/yyyy y HH:mm")
    void constantes() {
        assertAll(
                () -> assertEquals(24, RecordatoriosServiceImpl.ANTELACION.toHours()),
                () -> assertEquals("Tiene una cita el 01/01/2027 a las 00:00.",
                        RecordatoriosServiceImpl.mensaje(LocalDateTime.of(2027, 1, 1, 0, 0))));
    }
}
