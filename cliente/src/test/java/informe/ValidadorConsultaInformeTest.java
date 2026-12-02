package informe;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * CU16 - Cliente: validación del formato del id de paciente (D-013 y D-051).
 *
 * Diseño de los casos (clases de equivalencia, valores límite y conjetura de errores):
 * | Entrada            | Clase                         | Valores probados                    | Resultado esperado          |
 * | id de paciente     | número entero positivo        | 1 (límite), 101, " 12 ", máximo long | válido                      |
 * | id de paciente     | vacío                         | null, "", "   "                     | "Escribe el id del paciente" |
 * | id de paciente     | cero o negativo               | 0 (límite), -1 (límite), -50        | debe ser un número positivo |
 * | id de paciente     | no numérico                   | "abc", "1.5", "12a", "1 2", demasiado grande | debe ser un número positivo |
 */
class ValidadorConsultaInformeTest {

    private static final String NO_POSITIVO = "El id del paciente debe ser un número positivo";

    @ParameterizedTest(name = "\"{0}\" es válido")
    @ValueSource(strings = {"1", "101", " 12 ", "9223372036854775807"})
    @DisplayName("Un número entero positivo es un id de paciente válido (límite 1)")
    void idValido(String texto) {
        assertTrue(ValidadorConsultaInforme.validarPacienteId(texto).isEmpty());
    }

    @ParameterizedTest(name = "\"{0}\" está vacío")
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "\t"})
    @DisplayName("Sin id de paciente se pide escribirlo")
    void idVacio(String texto) {
        assertEquals(List.of("Escribe el id del paciente"), ValidadorConsultaInforme.validarPacienteId(texto));
    }

    @ParameterizedTest(name = "\"{0}\" no es positivo")
    @ValueSource(strings = {"0", "-1", "-50"})
    @DisplayName("Un id cero o negativo no es válido (límites 0 y -1)")
    void idNoPositivo(String texto) {
        assertEquals(List.of(NO_POSITIVO), ValidadorConsultaInforme.validarPacienteId(texto));
    }

    @ParameterizedTest(name = "\"{0}\" no es un número")
    @ValueSource(strings = {"abc", "1.5", "12a", "1 2", "9223372036854775808"})
    @DisplayName("Un texto que no es un número entero no es válido")
    void idNoNumerico(String texto) {
        assertEquals(List.of(NO_POSITIVO), ValidadorConsultaInforme.validarPacienteId(texto));
    }

    @ParameterizedTest(name = "\"{0}\" -> {1}")
    @CsvSource({"1, 1", "' 101 ', 101", "9223372036854775807, 9223372036854775807"})
    @DisplayName("Un id válido se convierte en número quitando los espacios")
    void convertir(String texto, long esperado) {
        assertEquals(esperado, ValidadorConsultaInforme.pacienteId(texto));
    }

    @Test
    @DisplayName("Convertir un id no válido lanza IllegalArgumentException")
    void convertirNoValido() {
        // Ejecutar
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> ValidadorConsultaInforme.pacienteId("abc"));
        // Comprobar
        assertEquals("El id del paciente no es válido", e.getMessage());
    }
}
