package informe;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** CU16 - Cliente: tabla de informes de un paciente y texto del informe completo. */
class ModeloTablaInformesTest {

    private static final LocalDateTime FECHA = LocalDateTime.of(2026, 11, 30, 10, 5);
    private static final ResumenInforme PRIMERO = new ResumenInforme(2, 6, 3, "dr.lopez", FECHA);
    private static final ResumenInforme SIN_FECHA = new ResumenInforme(1, 5, 1, "dra.garcia", null);

    private ModeloTablaInformes modelo;

    @BeforeEach
    void setUp() {
        modelo = new ModeloTablaInformes();
        modelo.setInformes(List.of(PRIMERO, SIN_FECHA));
    }

    private static InformePrueba informe(String recomendaciones, LocalDateTime fecha) {
        return new InformePrueba(2, 6, 101, 3, "Nódulo de 4 mm", "Baja sospecha", recomendaciones, "dr.lopez", fecha);
    }

    // ---- Tabla ----

    @Test
    @DisplayName("La tabla tiene las columnas de la issue")
    void columnas() {
        assertAll(
                () -> assertEquals(5, modelo.getColumnCount()),
                () -> assertEquals("Informe", modelo.getColumnName(0)),
                () -> assertEquals("Solicitud", modelo.getColumnName(1)),
                () -> assertEquals("Tipo de prueba", modelo.getColumnName(2)),
                () -> assertEquals("Médico", modelo.getColumnName(3)),
                () -> assertEquals("Fecha", modelo.getColumnName(4)));
    }

    @Test
    @DisplayName("Cada fila muestra el informe, la solicitud, el tipo de prueba, el médico y la fecha")
    void valoresDeUnaFila() {
        assertAll(
                () -> assertEquals(2, modelo.getRowCount()),
                () -> assertEquals(2L, modelo.getValueAt(0, 0)),
                () -> assertEquals(6L, modelo.getValueAt(0, 1)),
                () -> assertEquals("ID 3", modelo.getValueAt(0, 2)),
                () -> assertEquals("dr.lopez", modelo.getValueAt(0, 3)),
                () -> assertEquals("30/11/2026 10:05", modelo.getValueAt(0, 4)),
                () -> assertEquals("", modelo.getValueAt(0, 5)),
                () -> assertEquals("", modelo.getValueAt(1, 4)));
    }

    @Test
    @DisplayName("Se obtiene el informe de una fila de la tabla")
    void informeDeUnaFila() {
        assertSame(SIN_FECHA, modelo.getInforme(1));
    }

    @ParameterizedTest(name = "fila {0} fuera de la tabla")
    @ValueSource(ints = {-1, 2, 50})
    @DisplayName("Una fila fuera de la tabla no tiene informe (valores límite)")
    void filaFueraDeLaTabla(int fila) {
        assertNull(modelo.getInforme(fila));
    }

    @Test
    @DisplayName("Cambiar los informes avisa a la tabla y una lista nula la vacía")
    void cambiarInformes() {
        // Preparar
        AtomicInteger avisos = new AtomicInteger();
        modelo.addTableModelListener(e -> avisos.incrementAndGet());
        // Ejecutar
        modelo.setInformes(null);
        // Comprobar
        assertAll(
                () -> assertEquals(0, modelo.getRowCount()),
                () -> assertEquals(1, avisos.get()));
    }

    // ---- Texto del informe completo ----

    @Test
    @DisplayName("El texto del informe muestra los datos, los hallazgos, la conclusión y las recomendaciones")
    void textoCompleto() {
        // Ejecutar
        String texto = ModeloTablaInformes.textoInforme(informe("Control en 6 meses", FECHA));
        // Comprobar
        assertEquals("Informe 2 · solicitud 6 · tipo de prueba ID 3\n"
                + "Médico: dr.lopez · 30/11/2026 10:05\n\n"
                + "Hallazgos:\nNódulo de 4 mm\n\n"
                + "Conclusión:\nBaja sospecha\n\n"
                + "Recomendaciones:\nControl en 6 meses", texto);
    }

    @ParameterizedTest(name = "recomendaciones = \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    @DisplayName("Sin recomendaciones el texto lo indica")
    void sinRecomendaciones(String recomendaciones) {
        assertTrue(ModeloTablaInformes.textoInforme(informe(recomendaciones, FECHA))
                .endsWith("Recomendaciones:\nSin recomendaciones"));
    }

    @Test
    @DisplayName("Un informe sin fecha muestra la fecha vacía")
    void textoSinFecha() {
        assertTrue(ModeloTablaInformes.textoInforme(informe(null, null)).contains("Médico: dr.lopez · \n"));
    }
}
