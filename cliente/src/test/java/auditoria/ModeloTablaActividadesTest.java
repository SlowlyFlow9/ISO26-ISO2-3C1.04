package auditoria;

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
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/** CU40 - Cliente: tabla de la pantalla de auditoría de actividades. */
class ModeloTablaActividadesTest {

    private static final ActividadUsuario COMPLETA = new ActividadUsuario(1, "lucia", "PERSONAL_ADMINISTRATIVO",
            LocalDateTime.of(2026, 12, 9, 10, 5, 30), OperacionActividad.MODIFICACION, "/pacientes", 7L,
            ResultadoActividad.CORRECTA);
    private static final ActividadUsuario VACIA = new ActividadUsuario(2, null, null, null, null, null, null, null);

    private ModeloTablaActividades modelo;

    @BeforeEach
    void setUp() {
        modelo = new ModeloTablaActividades();
        modelo.setActividades(List.of(COMPLETA, VACIA));
    }

    @Test
    @DisplayName("La tabla tiene las columnas de la issue")
    void columnas() {
        assertAll(
                () -> assertEquals(7, modelo.getColumnCount()),
                () -> assertEquals("Fecha y hora", modelo.getColumnName(0)),
                () -> assertEquals("Usuario", modelo.getColumnName(1)),
                () -> assertEquals("Rol", modelo.getColumnName(2)),
                () -> assertEquals("Operación", modelo.getColumnName(3)),
                () -> assertEquals("Recurso", modelo.getColumnName(4)),
                () -> assertEquals("Id", modelo.getColumnName(5)),
                () -> assertEquals("Resultado", modelo.getColumnName(6)));
    }

    @Test
    @DisplayName("Cada fila muestra la actividad con la fecha formateada y los textos legibles")
    void valores() {
        assertAll(
                () -> assertEquals(2, modelo.getRowCount()),
                () -> assertEquals("09/12/2026 10:05:30", modelo.getValueAt(0, 0)),
                () -> assertEquals("lucia", modelo.getValueAt(0, 1)),
                () -> assertEquals("PERSONAL_ADMINISTRATIVO", modelo.getValueAt(0, 2)),
                () -> assertEquals("Modificación", modelo.getValueAt(0, 3)),
                () -> assertEquals("/pacientes", modelo.getValueAt(0, 4)),
                () -> assertEquals("7", modelo.getValueAt(0, 5)),
                () -> assertEquals("Correcta", modelo.getValueAt(0, 6)),
                () -> assertEquals("", modelo.getValueAt(0, 7)));
    }

    @ParameterizedTest(name = "columna {0}")
    @ValueSource(ints = {0, 1, 2, 3, 4, 5, 6})
    @DisplayName("Una actividad sin datos muestra las celdas vacías sin fallar")
    void celdasVacias(int columna) {
        assertEquals("", modelo.getValueAt(1, columna));
    }

    @Test
    @DisplayName("Se obtiene la actividad de una fila")
    void actividadDeUnaFila() {
        assertSame(COMPLETA, modelo.getActividad(0));
    }

    @ParameterizedTest(name = "fila {0}")
    @ValueSource(ints = {-1, 2, 30})
    @DisplayName("Una fila fuera de la tabla no tiene actividad (valores límite)")
    void filaFueraDeLaTabla(int fila) {
        assertNull(modelo.getActividad(fila));
    }

    @Test
    @DisplayName("Cambiar las actividades avisa a la tabla y una lista nula la vacía")
    void cambiarActividades() {
        // Preparar
        AtomicInteger avisos = new AtomicInteger();
        modelo.addTableModelListener(e -> avisos.incrementAndGet());
        // Ejecutar
        modelo.setActividades(null);
        // Comprobar
        assertAll(
                () -> assertEquals(0, modelo.getRowCount()),
                () -> assertEquals(1, avisos.get()));
    }

    @ParameterizedTest
    @EnumSource(OperacionActividad.class)
    @DisplayName("Cada operación tiene un texto legible")
    void textoOperacion(OperacionActividad operacion) {
        assertEquals(switch (operacion) {
            case ALTA -> "Alta";
            case MODIFICACION -> "Modificación";
            case BAJA -> "Baja";
        }, operacion.toString());
    }

    @Test
    @DisplayName("Cada resultado tiene un texto legible")
    void textoResultado() {
        assertAll(
                () -> assertEquals("Correcta", ResultadoActividad.CORRECTA.toString()),
                () -> assertEquals("Denegada", ResultadoActividad.DENEGADA.toString()));
    }
}
