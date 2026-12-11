package auditoria;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * CU40 - Servidor: qué peticiones se auditan (D-067).
 *
 * Diseño de los casos (clases de equivalencia y valores límite):
 * | Entrada        | Se audita                                | No se audita                         |
 * | método HTTP    | POST, PUT, PATCH, DELETE (y en minúsculas) | GET, HEAD, OPTIONS, nulo o vacío   |
 * | código HTTP    | 200 a 299, 403                           | 199, 300, 400, 401, 404, 409, 500    |
 * Valores límite del código: 199, 200, 299 y 300; 402, 403 y 404.
 */
class OperacionYResultadoActividadTest {

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource({"POST, ALTA", "PUT, MODIFICACION", "PATCH, MODIFICACION", "DELETE, BAJA", "post, ALTA", "Delete, BAJA"})
    @DisplayName("Los métodos que modifican datos tienen su operación, sin importar las mayúsculas")
    void metodosQueModifican(String metodo, OperacionActividad esperada) {
        assertEquals(esperada, OperacionActividad.desdeMetodo(metodo));
    }

    @ParameterizedTest(name = "\"{0}\" no modifica")
    @NullAndEmptySource
    @ValueSource(strings = {"GET", "HEAD", "OPTIONS", "TRACE", "POSTE"})
    @DisplayName("Los métodos que no modifican datos no se auditan")
    void metodosQueNoModifican(String metodo) {
        assertNull(OperacionActividad.desdeMetodo(metodo));
    }

    @ParameterizedTest(name = "HTTP {0} -> {1}")
    @CsvSource({"200, CORRECTA", "201, CORRECTA", "204, CORRECTA", "299, CORRECTA", "403, DENEGADA"})
    @DisplayName("Las respuestas 2xx son correctas y la 403 denegada (valores límite 200 y 299)")
    void codigosAuditados(int codigo, ResultadoActividad esperado) {
        assertEquals(esperado, ResultadoActividad.desdeCodigo(codigo));
    }

    @ParameterizedTest(name = "HTTP {0} no se audita")
    @ValueSource(ints = {0, 199, 300, 400, 401, 402, 404, 405, 409, 500})
    @DisplayName("El resto de respuestas no se auditan (valores límite 199, 300, 402 y 404)")
    void codigosNoAuditados(int codigo) {
        assertNull(ResultadoActividad.desdeCodigo(codigo));
    }
}
