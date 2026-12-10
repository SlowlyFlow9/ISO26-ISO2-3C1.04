package auditoria;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * CU40 - Servidor: registro de actividades en memoria (D-024 y D-067).
 * Casos: ids (0 nuevo, positivo respetado, negativo no válido: límites -1, 0 y 1), orden de guardado
 * y que la lista devuelta no permita cambiar el registro.
 */
class ActividadesRepositorioMemoriaTest {

    private static final LocalDateTime FECHA = LocalDateTime.of(2026, 12, 9, 10, 0);

    private ActividadesRepositorioMemoria repositorio;

    @BeforeEach
    void setUp() {
        repositorio = new ActividadesRepositorioMemoria();
    }

    private static ActividadUsuario actividad(long id) {
        return new ActividadUsuario(id, "admin", "ADMINISTRADOR", FECHA, OperacionActividad.ALTA, "/roles", null,
                ResultadoActividad.CORRECTA);
    }

    @Test
    @DisplayName("Un registro nuevo está vacío")
    void vacio() {
        assertTrue(repositorio.todas().isEmpty());
    }

    @Test
    @DisplayName("Una actividad con id 0 recibe un id nuevo y una con id positivo lo conserva")
    void asignaIds() {
        // Ejecutar
        ActividadUsuario primera = repositorio.guardar(actividad(0));
        ActividadUsuario conId = repositorio.guardar(actividad(7));
        ActividadUsuario siguiente = repositorio.guardar(actividad(0));
        // Comprobar
        assertAll(
                () -> assertEquals(1, primera.id()),
                () -> assertEquals(7, conId.id()),
                () -> assertEquals(8, siguiente.id()),
                () -> assertEquals(List.of(1L, 7L, 8L), repositorio.todas().stream().map(ActividadUsuario::id).toList()));
    }

    @Test
    @DisplayName("conId devuelve una copia con otro id y los demás datos iguales")
    void conIdCopia() {
        // Preparar
        ActividadUsuario original = actividad(0);
        // Ejecutar
        ActividadUsuario copia = original.conId(3);
        // Comprobar
        assertAll(
                () -> assertNotSame(original, copia),
                () -> assertEquals(3, copia.id()),
                () -> assertEquals(original, copia.conId(0)));
    }

    @ParameterizedTest(name = "id {0}")
    @ValueSource(longs = {-1, -20})
    @DisplayName("Una actividad con id negativo no se guarda (valor límite -1)")
    void idNegativo(long id) {
        // Ejecutar
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> repositorio.guardar(actividad(id)));
        // Comprobar
        assertAll(
                () -> assertEquals("El identificador no puede ser negativo", e.getMessage()),
                () -> assertTrue(repositorio.todas().isEmpty()));
    }

    @Test
    @DisplayName("Una actividad nula no se guarda")
    void actividadNula() {
        assertEquals("La actividad no puede ser nula",
                assertThrows(IllegalArgumentException.class, () -> repositorio.guardar(null)).getMessage());
    }

    @Test
    @DisplayName("La lista devuelta es una copia que no se puede modificar")
    void listaInmutable() {
        // Preparar
        repositorio.guardar(actividad(0));
        List<ActividadUsuario> todas = repositorio.todas();
        // Ejecutar y comprobar
        assertAll(
                () -> assertThrows(UnsupportedOperationException.class, () -> todas.add(actividad(0))),
                () -> assertEquals(1, repositorio.todas().size()));
    }
}
