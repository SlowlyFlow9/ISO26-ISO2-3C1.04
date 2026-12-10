package auditoria;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * CU40 - Cliente: validación del formato de los filtros de la auditoría de actividades (D-013 y D-067).
 *
 * Diseño de los casos (clases de equivalencia, valores límite y conjetura de errores):
 * | Entrada        | Clase válida                         | Clases no válidas                                  |
 * | fecha desde/hasta | vacía o dd/MM/aaaa que existe     | otro formato, día o mes imposibles, 29/02 en año no bisiesto |
 * | intervalo      | desde anterior o igual a hasta       | desde posterior a hasta                            |
 * Valores límite: 01/01 y 31/12, 29/02 en año bisiesto (2028) y no bisiesto (2026), desde igual a hasta y un día después.
 */
class ValidadorFiltroActividadesTest {

    // ---- Fechas válidas ----

    @ParameterizedTest(name = "desde=\"{0}\" es válido")
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "01/01/2026", "31/12/2026", "29/02/2028", " 09/12/2026 "})
    @DisplayName("Una fecha vacía o con formato dd/MM/aaaa que existe es válida (valores límite)")
    void fechaValida(String fecha) {
        assertTrue(ValidadorFiltroActividades.validar(fecha, fecha).isEmpty());
    }

    @Test
    @DisplayName("Desde igual a hasta es un intervalo válido (valor límite)")
    void desdeIgualAHasta() {
        assertTrue(ValidadorFiltroActividades.validar("09/12/2026", "09/12/2026").isEmpty());
    }

    // ---- Fechas no válidas ----

    @ParameterizedTest(name = "\"{0}\" no es válida")
    @ValueSource(strings = {"29/02/2026", "31/04/2026", "32/01/2026", "00/01/2026", "10/13/2026",
        "2026-12-09", "9/12/2026", "ayer", "09/12/26"})
    @DisplayName("Una fecha con otro formato o que no existe no es válida")
    void fechaNoValida(String fecha) {
        assertAll(
                () -> assertEquals(List.of("La fecha desde debe tener el formato dd/MM/aaaa"),
                        ValidadorFiltroActividades.validar(fecha, null)),
                () -> assertEquals(List.of("La fecha hasta debe tener el formato dd/MM/aaaa"),
                        ValidadorFiltroActividades.validar(null, fecha)));
    }

    @Test
    @DisplayName("Desde un día después de hasta no es válido (valor límite)")
    void desdePosterior() {
        assertEquals(List.of("La fecha desde no puede ser posterior a la fecha hasta"),
                ValidadorFiltroActividades.validar("10/12/2026", "09/12/2026"));
    }

    @Test
    @DisplayName("Con las dos fechas mal se informa de los dos errores")
    void dosErrores() {
        assertEquals(2, ValidadorFiltroActividades.validar("mal", "mal").size());
    }

    // ---- Crear el filtro ----

    @Test
    @DisplayName("El filtro quita los espacios y convierte las fechas")
    void crearFiltro() {
        // Ejecutar
        FiltroActividades filtro = ValidadorFiltroActividades.crearFiltro(" lucia ", " /pacientes ",
                "01/12/2026", "09/12/2026");
        // Comprobar
        assertEquals(new FiltroActividades("lucia", "/pacientes", LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 9)), filtro);
    }

    @ParameterizedTest(name = "texto \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {"  "})
    @DisplayName("Un texto vacío no filtra")
    void textoVacioNoFiltra(String texto) {
        // Ejecutar
        FiltroActividades filtro = ValidadorFiltroActividades.crearFiltro(texto, texto, texto, texto);
        // Comprobar
        assertAll(
                () -> assertNull(filtro.usuario()),
                () -> assertNull(filtro.recurso()),
                () -> assertNull(filtro.desde()),
                () -> assertNull(filtro.hasta()));
    }

    @ParameterizedTest(name = "desde={0}, hasta={1}")
    @CsvSource({"mal, ''", "10/12/2026, 09/12/2026"})
    @DisplayName("Crear un filtro con fechas no válidas lanza IllegalArgumentException")
    void crearFiltroNoValido(String desde, String hasta) {
        // Ejecutar
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> ValidadorFiltroActividades.crearFiltro(null, null, desde, hasta));
        // Comprobar
        assertEquals("Los filtros de la consulta no son válidos", e.getMessage());
    }

    @Test
    @DisplayName("El filtro sin restricciones no tiene ningún valor")
    void sinFiltros() {
        assertEquals(new FiltroActividades(null, null, null, null), FiltroActividades.sinFiltros());
    }
}
