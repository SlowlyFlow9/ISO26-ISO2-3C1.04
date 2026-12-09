package permiso;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import paciente.Rol;

/** CU39 - Servidor: catálogo fijo de permisos y permisos de los roles básicos (D-066). */
class PermisoTest {

    @Test
    @DisplayName("El catálogo tiene 11 permisos con código, nombre y descripción y sin códigos repetidos")
    void catalogo() {
        // Preparar
        List<String> codigos = Permiso.CATALOGO.stream().map(Permiso::codigo).toList();
        // Ejecutar y comprobar
        assertAll(
                () -> assertEquals(11, Permiso.CATALOGO.size()),
                () -> assertEquals(codigos.size(), codigos.stream().distinct().count()),
                () -> assertTrue(Permiso.CATALOGO.stream().allMatch(p -> !p.codigo().isBlank()
                        && !p.nombre().isBlank() && !p.descripcion().isBlank())));
    }

    @ParameterizedTest
    @EnumSource(Rol.class)
    @DisplayName("Cada rol básico tiene permisos fijos y todos existen en el catálogo")
    void permisosBasicos(Rol rol) {
        // Ejecutar
        List<String> permisos = Permiso.PERMISOS_BASICOS.get(rol.name());
        // Comprobar
        assertAll(
                () -> assertFalse(permisos.isEmpty()),
                () -> assertTrue(permisos.stream().allMatch(Permiso::existe)));
    }

    @ParameterizedTest(name = "\"{0}\" existe")
    @ValueSource(strings = {"CITAS_PROPIAS_CONSULTAR", "INFORMES_CREAR", "AUDITORIA_CONSULTAR"})
    @DisplayName("Los códigos del catálogo existen (el primero, uno intermedio y el último)")
    void existe(String codigo) {
        assertTrue(Permiso.existe(codigo));
    }

    @ParameterizedTest(name = "\"{0}\" no existe")
    @NullAndEmptySource
    @ValueSource(strings = {"VOLAR", "informes_crear", " INFORMES_CREAR"})
    @DisplayName("Un código nulo, vacío, desconocido o con otras mayúsculas o espacios no existe")
    void noExiste(String codigo) {
        assertFalse(Permiso.existe(codigo));
    }
}
