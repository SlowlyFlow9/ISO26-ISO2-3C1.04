package informe;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * CU15 - Cliente: validación del formato de un informe (D-013 y D-049).
 *
 * Diseño de los casos (clases de equivalencia, valores límite y conjetura de errores):
 * | Dato            | Clase válida             | Clases no válidas                    | Límites probados        |
 * | solicitudId     | mayor que 0              | 0 y negativos                        | 1 / 0 y -1              |
 * | hallazgos       | 1 a 2000 caracteres      | null, vacío, solo espacios, > 2000   | 1, 2000 / 0, 2001       |
 * | conclusión      | 1 a 2000 caracteres      | null, vacío, solo espacios, > 2000   | 1, 2000 / 0, 2001       |
 * | recomendaciones | null, vacío o 1 a 2000   | > 2000                               | 2000 / 2001             |
 * Conjetura de errores: espacios alrededor del texto (no cuentan), datos nulos y varios errores a la vez.
 */
class ValidadorInformeTest {

    private static final int MAXIMO = ValidadorInforme.MAXIMO_CARACTERES;

    private static String texto(int longitud) {
        return "a".repeat(longitud);
    }

    // ---- Clase válida ----

    @Test
    @DisplayName("Un informe con solicitud, hallazgos y conclusión es válido")
    void informeValido() {
        // Preparar
        DatosCreacionInforme datos = new DatosCreacionInforme(1, "Nódulo de 4 mm", "Control en 6 meses", null);
        // Ejecutar
        List<String> errores = ValidadorInforme.validar(datos);
        // Comprobar
        assertTrue(errores.isEmpty());
    }

    @ParameterizedTest(name = "textos de {0} caracteres son válidos")
    @ValueSource(ints = {1, 2, 1999, 2000})
    @DisplayName("Los textos entre 1 y 2000 caracteres son válidos (valores límite)")
    void longitudesValidas(int longitud) {
        // Preparar
        DatosCreacionInforme datos = new DatosCreacionInforme(1, texto(longitud), texto(longitud), texto(longitud));
        // Ejecutar y comprobar
        assertTrue(ValidadorInforme.validar(datos).isEmpty());
    }

    @Test
    @DisplayName("Los espacios alrededor del texto no cuentan para el máximo")
    void espaciosNoCuentan() {
        // Preparar
        String conEspacios = "   " + texto(MAXIMO) + "   ";
        DatosCreacionInforme datos = new DatosCreacionInforme(1, conEspacios, conEspacios, conEspacios);
        // Ejecutar y comprobar
        assertTrue(ValidadorInforme.validar(datos).isEmpty());
    }

    @ParameterizedTest(name = "recomendaciones = \"{0}\" es válido")
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "Repetir en 6 meses"})
    @DisplayName("Las recomendaciones son opcionales")
    void recomendacionesOpcionales(String recomendaciones) {
        // Preparar
        DatosCreacionInforme datos = new DatosCreacionInforme(1, "H", "C", recomendaciones);
        // Ejecutar y comprobar
        assertTrue(ValidadorInforme.validar(datos).isEmpty());
    }

    // ---- Clases no válidas ----

    @ParameterizedTest(name = "solicitudId = {0} no es válido")
    @ValueSource(longs = {0, -1, Long.MIN_VALUE})
    @DisplayName("Sin una prueba seleccionada (id no positivo) se pide seleccionarla")
    void solicitudNoValida(long solicitudId) {
        // Preparar
        DatosCreacionInforme datos = new DatosCreacionInforme(solicitudId, "H", "C", null);
        // Ejecutar y comprobar
        assertEquals(List.of("Selecciona la prueba que vas a informar"), ValidadorInforme.validar(datos));
    }

    @ParameterizedTest(name = "hallazgos = \"{0}\" no es válido")
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t\n "})
    @DisplayName("Los hallazgos vacíos o con solo espacios son obligatorios")
    void hallazgosVacios(String hallazgos) {
        // Preparar
        DatosCreacionInforme datos = new DatosCreacionInforme(1, hallazgos, "C", null);
        // Ejecutar y comprobar
        assertEquals(List.of("Los hallazgos son obligatorios"), ValidadorInforme.validar(datos));
    }

    @ParameterizedTest(name = "conclusión = \"{0}\" no es válida")
    @NullAndEmptySource
    @ValueSource(strings = {" ", "\t\n "})
    @DisplayName("La conclusión vacía o con solo espacios es obligatoria")
    void conclusionVacia(String conclusion) {
        // Preparar
        DatosCreacionInforme datos = new DatosCreacionInforme(1, "H", conclusion, null);
        // Ejecutar y comprobar
        assertEquals(List.of("La conclusión es obligatoria"), ValidadorInforme.validar(datos));
    }

    @ParameterizedTest(name = "{0} con 2001 caracteres -> {1}")
    @CsvSource(delimiter = '|', value = {
        "hallazgos       | Los hallazgos no pueden superar 2000 caracteres",
        "conclusion      | La conclusión no puede superar 2000 caracteres",
        "recomendaciones | Las recomendaciones no pueden superar 2000 caracteres"
    })
    @DisplayName("Un texto de 2001 caracteres supera el máximo (valor límite)")
    void textoDemasiadoLargo(String campo, String errorEsperado) {
        // Preparar
        String largo = texto(MAXIMO + 1);
        DatosCreacionInforme datos = new DatosCreacionInforme(1,
                campo.equals("hallazgos") ? largo : "H",
                campo.equals("conclusion") ? largo : "C",
                campo.equals("recomendaciones") ? largo : null);
        // Ejecutar y comprobar
        assertEquals(List.of(errorEsperado), ValidadorInforme.validar(datos));
    }

    @Test
    @DisplayName("Sin datos se indica que faltan los datos del informe")
    void sinDatos() {
        assertEquals(List.of("Faltan los datos del informe"), ValidadorInforme.validar(null));
    }

    @Test
    @DisplayName("Con varios errores se informa de todos a la vez")
    void variosErrores() {
        // Preparar
        DatosCreacionInforme datos = new DatosCreacionInforme(0, "", texto(MAXIMO + 1), texto(MAXIMO + 1));
        // Ejecutar
        List<String> errores = ValidadorInforme.validar(datos);
        // Comprobar
        assertAll(
                () -> assertEquals(4, errores.size()),
                () -> assertEquals("Selecciona la prueba que vas a informar", errores.get(0)),
                () -> assertEquals("Los hallazgos son obligatorios", errores.get(1)),
                () -> assertEquals("La conclusión no puede superar 2000 caracteres", errores.get(2)),
                () -> assertEquals("Las recomendaciones no pueden superar 2000 caracteres", errores.get(3)));
    }
}
