package informe;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** CU15 - Cliente: datos de la tabla de pruebas pendientes de informe. */
class ModeloTablaPendientesInformeTest {

    private static final SolicitudPendienteInforme PRIMERA =
            new SolicitudPendienteInforme(7, 70, 2, LocalDateTime.of(2026, 11, 20, 9, 5));
    private static final SolicitudPendienteInforme SIN_FECHA = new SolicitudPendienteInforme(8, 80, 3, null);

    private ModeloTablaPendientesInforme modelo;

    @BeforeEach
    void setUp() {
        modelo = new ModeloTablaPendientesInforme();
        modelo.setSolicitudes(List.of(PRIMERA, SIN_FECHA));
    }

    @Test
    @DisplayName("La tabla tiene las columnas de la issue")
    void columnas() {
        assertAll(
                () -> assertEquals(4, modelo.getColumnCount()),
                () -> assertEquals("Solicitud", modelo.getColumnName(0)),
                () -> assertEquals("Paciente", modelo.getColumnName(1)),
                () -> assertEquals("Tipo de prueba", modelo.getColumnName(2)),
                () -> assertEquals("Fecha de solicitud", modelo.getColumnName(3)));
    }

    @Test
    @DisplayName("Cada fila muestra la solicitud, el paciente, el tipo de prueba y la fecha formateada")
    void valoresDeUnaFila() {
        assertAll(
                () -> assertEquals(2, modelo.getRowCount()),
                () -> assertEquals(7L, modelo.getValueAt(0, 0)),
                () -> assertEquals(70L, modelo.getValueAt(0, 1)),
                () -> assertEquals("ID 2", modelo.getValueAt(0, 2)),
                () -> assertEquals("20/11/2026 09:05", modelo.getValueAt(0, 3)),
                () -> assertEquals("", modelo.getValueAt(0, 4)));
    }

    @Test
    @DisplayName("Una solicitud sin fecha muestra la fecha vacía")
    void sinFecha() {
        assertEquals("", modelo.getValueAt(1, 3));
    }

    @Test
    @DisplayName("Se obtiene la solicitud de una fila de la tabla")
    void solicitudDeUnaFila() {
        assertSame(SIN_FECHA, modelo.getSolicitud(1));
    }

    @ParameterizedTest(name = "fila {0} fuera de la tabla")
    @ValueSource(ints = {-1, 2, 100})
    @DisplayName("Una fila fuera de la tabla no tiene solicitud (valores límite)")
    void filaFueraDeLaTabla(int fila) {
        assertNull(modelo.getSolicitud(fila));
    }

    @Test
    @DisplayName("Cambiar las solicitudes avisa a la tabla y una lista nula la vacía")
    void cambiarSolicitudes() {
        // Preparar
        AtomicInteger avisos = new AtomicInteger();
        modelo.addTableModelListener(e -> avisos.incrementAndGet());
        // Ejecutar
        modelo.setSolicitudes(null);
        // Comprobar
        assertAll(
                () -> assertEquals(0, modelo.getRowCount()),
                () -> assertEquals(1, avisos.get()));
    }
}
