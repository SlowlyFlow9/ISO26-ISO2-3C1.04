package permiso;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * CU39 - Servidor: permisos de los roles y su historial en memoria (D-024 y D-066).
 *
 * Casos: un rol sin permisos devuelve la lista vacía; guardar sustituye la lista y guarda una copia;
 * ids de cambio (0 nuevo, positivo respetado y negativo no válido: límites -1, 0 y 1); historial del más
 * reciente al más antiguo y solo del rol pedido.
 */
class PermisosRepositorioMemoriaTest {

    private static final LocalDateTime FECHA = LocalDateTime.of(2026, 12, 9, 10, 0);

    private PermisosRepositorioMemoria repositorio;

    @BeforeEach
    void setUp() {
        repositorio = new PermisosRepositorioMemoria();
    }

    private static CambioPermisos cambio(long id, long rolId, List<String> nuevos) {
        return new CambioPermisos(id, rolId, List.of(), nuevos, "admin", FECHA);
    }

    // ---- Permisos de un rol ----

    @Test
    @DisplayName("Un rol sin permisos guardados devuelve la lista vacía")
    void sinPermisos() {
        assertTrue(repositorio.permisosDe(5).isEmpty());
    }

    @Test
    @DisplayName("Guardar sustituye los permisos del rol y no afecta a otros roles")
    void guardarSustituye() {
        // Preparar
        repositorio.guardar(5, List.of("A", "B"));
        repositorio.guardar(6, List.of("C"));
        // Ejecutar
        repositorio.guardar(5, List.of("B"));
        // Comprobar
        assertAll(
                () -> assertEquals(List.of("B"), repositorio.permisosDe(5)),
                () -> assertEquals(List.of("C"), repositorio.permisosDe(6)));
    }

    @Test
    @DisplayName("Se guarda una copia: cambiar la lista original después no cambia lo guardado")
    void guardaCopia() {
        // Preparar
        List<String> original = new ArrayList<>(List.of("A"));
        // Ejecutar
        repositorio.guardar(5, original);
        original.add("B");
        // Comprobar
        assertEquals(List.of("A"), repositorio.permisosDe(5));
    }

    @Test
    @DisplayName("No se pueden guardar permisos nulos")
    void permisosNulos() {
        // Ejecutar
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> repositorio.guardar(5, null));
        // Comprobar
        assertEquals("Los permisos no pueden ser nulos", e.getMessage());
    }

    // ---- Historial ----

    @Test
    @DisplayName("Un cambio con id 0 recibe un id nuevo y uno con id positivo lo conserva")
    void asignaIds() {
        // Ejecutar
        CambioPermisos primero = repositorio.guardarCambio(cambio(0, 5, List.of("A")));
        CambioPermisos conId = repositorio.guardarCambio(cambio(7, 5, List.of("B")));
        CambioPermisos siguiente = repositorio.guardarCambio(cambio(0, 5, List.of("C")));
        // Comprobar
        assertAll(
                () -> assertEquals(1, primero.id()),
                () -> assertEquals(7, conId.id()),
                () -> assertEquals(8, siguiente.id()));
    }

    @Test
    @DisplayName("conId devuelve una copia con otro id y los demás datos iguales")
    void conIdCopia() {
        // Preparar
        CambioPermisos original = cambio(0, 5, List.of("A"));
        // Ejecutar
        CambioPermisos copia = original.conId(3);
        // Comprobar
        assertAll(
                () -> assertNotSame(original, copia),
                () -> assertEquals(3, copia.id()),
                () -> assertEquals(original, copia.conId(0)));
    }

    @ParameterizedTest(name = "id {0}")
    @ValueSource(longs = {-1, -50})
    @DisplayName("Un cambio nulo o con id negativo no se guarda (valor límite -1)")
    void cambioNoValido(long id) {
        assertAll(
                () -> assertEquals("El identificador no puede ser negativo", assertThrows(
                        IllegalArgumentException.class, () -> repositorio.guardarCambio(cambio(id, 5, List.of())))
                        .getMessage()),
                () -> assertThrows(IllegalArgumentException.class, () -> repositorio.guardarCambio(null)),
                () -> assertTrue(repositorio.historial(5).isEmpty()));
    }

    @Test
    @DisplayName("El historial devuelve solo los cambios del rol, del más reciente al más antiguo")
    void historialOrdenado() {
        // Preparar
        repositorio.guardarCambio(cambio(0, 5, List.of("A")));
        repositorio.guardarCambio(cambio(0, 6, List.of("X")));
        repositorio.guardarCambio(cambio(0, 5, List.of("B")));
        // Ejecutar
        List<Long> ids = repositorio.historial(5).stream().map(CambioPermisos::id).toList();
        // Comprobar
        assertAll(
                () -> assertEquals(List.of(3L, 1L), ids),
                () -> assertEquals(1, repositorio.historial(6).size()),
                () -> assertTrue(repositorio.historial(99).isEmpty()));
    }
}
