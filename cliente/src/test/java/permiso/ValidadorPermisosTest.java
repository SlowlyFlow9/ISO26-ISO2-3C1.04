package permiso;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import rol.RolSistema;

/**
 * CU39 - Cliente: validación del formato de un cambio de permisos (D-013 y D-066).
 *
 * Diseño de los casos (clases de equivalencia y conjetura de errores):
 * | Entrada        | Clase válida                     | Clases no válidas                         |
 * | rol            | personalizado y activo           | sin rol, básico, personalizado inactivo   |
 * | permisos nuevos| distintos de los actuales        | nulos, iguales a los actuales             |
 * Conjetura de errores: quitar todos los permisos (lista vacía) es válido; el mismo conjunto en otro
 * orden no es un cambio; varios errores a la vez.
 */
class ValidadorPermisosTest {

    private static final Set<String> ACTUALES = Set.of("PRUEBAS_REALIZAR");

    private static RolSistema rol(boolean basico, boolean activo) {
        return new RolSistema(5, "Técnico", "Realiza pruebas", activo, basico, "admin", LocalDateTime.now());
    }

    // ---- Rol modificable ----

    @ParameterizedTest(name = "básico={0}, activo={1} -> modificable={2}")
    @CsvSource({"false, true, true", "false, false, false", "true, true, false", "true, false, false"})
    @DisplayName("Solo se pueden modificar los permisos de un rol personalizado y activo")
    void modificable(boolean basico, boolean activo, boolean esperado) {
        assertEquals(esperado, ValidadorPermisos.modificable(rol(basico, activo)));
    }

    @Test
    @DisplayName("Sin rol no hay nada que modificar")
    void sinRolNoModificable() {
        assertFalse(ValidadorPermisos.modificable(null));
    }

    // ---- Cambio válido ----

    @Test
    @DisplayName("Añadir un permiso a un rol personalizado activo es válido")
    void anadirPermiso() {
        assertTrue(ValidadorPermisos.validar(rol(false, true), ACTUALES,
                Set.of("PRUEBAS_REALIZAR", "INFORMES_CONSULTAR")).isEmpty());
    }

    @Test
    @DisplayName("Quitar todos los permisos (lista vacía) es válido")
    void quitarTodos() {
        assertTrue(ValidadorPermisos.validar(rol(false, true), ACTUALES, Set.of()).isEmpty());
    }

    // ---- Cambios no válidos ----

    @Test
    @DisplayName("Sin rol seleccionado se pide seleccionarlo")
    void sinRol() {
        assertEquals(List.of("Selecciona un rol"), ValidadorPermisos.validar(null, ACTUALES, Set.of()));
    }

    @Test
    @DisplayName("Los permisos de un rol básico no se pueden modificar")
    void rolBasico() {
        assertEquals(List.of("Los permisos de un rol básico no se pueden modificar"),
                ValidadorPermisos.validar(rol(true, true), ACTUALES, Set.of()));
    }

    @Test
    @DisplayName("Los permisos de un rol inactivo no se pueden modificar")
    void rolInactivo() {
        assertEquals(List.of("Los permisos de un rol inactivo no se pueden modificar"),
                ValidadorPermisos.validar(rol(false, false), ACTUALES, Set.of()));
    }

    @Test
    @DisplayName("Si no cambia ningún permiso, aunque estén en otro orden, no se envía")
    void sinCambios() {
        // Preparar
        Set<String> actuales = Set.of("A", "B");
        // Ejecutar y comprobar
        assertEquals(List.of("No has cambiado ningún permiso"),
                ValidadorPermisos.validar(rol(false, true), actuales, Set.of("B", "A")));
    }

    @Test
    @DisplayName("Sin permisos nuevos (nulos) se indica que faltan")
    void permisosNulos() {
        assertEquals(List.of("Faltan los permisos que se asignan"),
                ValidadorPermisos.validar(rol(false, true), ACTUALES, null));
    }

    @Test
    @DisplayName("Con varios errores se informa de todos a la vez")
    void variosErrores() {
        assertEquals(List.of("Los permisos de un rol básico no se pueden modificar", "No has cambiado ningún permiso"),
                ValidadorPermisos.validar(rol(true, true), ACTUALES, Set.of("PRUEBAS_REALIZAR")));
    }
}
