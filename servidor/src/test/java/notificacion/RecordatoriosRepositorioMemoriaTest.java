package notificacion;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * CU49 - Servidor: registro de citas avisadas y asignación de ids en el repositorio de notificaciones
 * de CU05 (D-024, D-047 y D-073).
 */
class RecordatoriosRepositorioMemoriaTest {

    private static final LocalDateTime FECHA = LocalDateTime.of(2026, 12, 10, 12, 0);

    private RecordatoriosRepositorioMemoria recordatorios;
    private NotificacionesRepositorioMemoria notificaciones;

    @BeforeEach
    void setUp() {
        recordatorios = new RecordatoriosRepositorioMemoria();
        notificaciones = new NotificacionesRepositorioMemoria();
    }

    private static Notificacion notificacion(long id, long pacienteId) {
        return new Notificacion(id, pacienteId, "Título", "Mensaje", FECHA, false);
    }

    // ---- Citas avisadas ----

    @Test
    @DisplayName("Una cita no está avisada hasta que se marca, y marcarla dos veces no cambia nada")
    void marcarAvisada() {
        // Preparar
        boolean antes = recordatorios.avisada(5);
        // Ejecutar
        recordatorios.marcarAvisada(5);
        recordatorios.marcarAvisada(5);
        // Comprobar
        assertAll(
                () -> assertFalse(antes),
                () -> assertTrue(recordatorios.avisada(5)),
                () -> assertFalse(recordatorios.avisada(6)));
    }

    // ---- Ids de las notificaciones (cambio de CU49 en el repositorio de CU05) ----

    @Test
    @DisplayName("Una notificación con id 0 recibe un id nuevo y consecutivo")
    void asignaIds() {
        // Ejecutar
        Notificacion primera = notificaciones.guardar(notificacion(0, 10));
        Notificacion segunda = notificaciones.guardar(notificacion(0, 10));
        // Comprobar
        assertAll(
                () -> assertEquals(1, primera.id()),
                () -> assertEquals(2, segunda.id()),
                () -> assertEquals(2, notificaciones.listarPorPaciente(10).size()));
    }

    @Test
    @DisplayName("Una notificación con id lo conserva, como antes, y los nuevos ids continúan a partir de él")
    void respetaIdExistente() {
        // Ejecutar
        Notificacion conId = notificaciones.guardar(notificacion(7, 10));
        Notificacion nueva = notificaciones.guardar(notificacion(0, 10));
        // Comprobar
        assertAll(
                () -> assertEquals(7, conId.id()),
                () -> assertEquals(8, nueva.id()),
                () -> assertEquals(List.of(7L, 8L),
                        notificaciones.listarPorPaciente(10).stream().map(Notificacion::id).toList()));
    }

    @Test
    @DisplayName("La notificación con id nuevo conserva el resto de sus datos")
    void conservaDatos() {
        // Preparar
        Notificacion original = new Notificacion(0, 20, "Recordatorio de cita", "Tiene una cita", FECHA, true);
        // Ejecutar
        Notificacion guardada = notificaciones.guardar(original);
        // Comprobar
        assertEquals(new Notificacion(1, 20, "Recordatorio de cita", "Tiene una cita", FECHA, true), guardada);
    }
}
