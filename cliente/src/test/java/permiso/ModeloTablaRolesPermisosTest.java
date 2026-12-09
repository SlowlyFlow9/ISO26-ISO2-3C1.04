package permiso;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import rol.RolSistema;

/** CU39 - Cliente: tabla de roles de la pantalla de permisos y texto del historial. */
class ModeloTablaRolesPermisosTest {

    private static final LocalDateTime FECHA = LocalDateTime.of(2026, 12, 9, 10, 30);
    private static final RolSistema MEDICO = new RolSistema(2, "MEDICO", "Rol básico del sistema", true, true,
            "Sistema", FECHA);
    private static final RolSistema BECARIO = new RolSistema(6, "Becario", null, false, false, "admin", FECHA);

    private ModeloTablaRolesPermisos modelo;

    @BeforeEach
    void setUp() {
        modelo = new ModeloTablaRolesPermisos();
        modelo.setRoles(List.of(MEDICO, BECARIO));
    }

    // ---- Tabla ----

    @Test
    @DisplayName("La tabla tiene las columnas rol, descripción, básico y activo")
    void columnas() {
        assertAll(
                () -> assertEquals(4, modelo.getColumnCount()),
                () -> assertEquals("Rol", modelo.getColumnName(0)),
                () -> assertEquals("Descripción", modelo.getColumnName(1)),
                () -> assertEquals("Básico", modelo.getColumnName(2)),
                () -> assertEquals("Activo", modelo.getColumnName(3)));
    }

    @Test
    @DisplayName("Cada fila muestra el nombre, la descripción y si es básico y activo")
    void valores() {
        assertAll(
                () -> assertEquals(2, modelo.getRowCount()),
                () -> assertEquals("MEDICO", modelo.getValueAt(0, 0)),
                () -> assertEquals("Rol básico del sistema", modelo.getValueAt(0, 1)),
                () -> assertEquals("Sí", modelo.getValueAt(0, 2)),
                () -> assertEquals("Sí", modelo.getValueAt(0, 3)),
                () -> assertEquals("", modelo.getValueAt(1, 1)),
                () -> assertEquals("No", modelo.getValueAt(1, 2)),
                () -> assertEquals("No", modelo.getValueAt(1, 3)),
                () -> assertEquals("", modelo.getValueAt(0, 4)));
    }

    @Test
    @DisplayName("Se obtiene el rol de una fila y la fila de un rol por su id")
    void rolYFila() {
        assertAll(
                () -> assertSame(BECARIO, modelo.getRol(1)),
                () -> assertEquals(1, modelo.filaDe(6)),
                () -> assertEquals(-1, modelo.filaDe(99)));
    }

    @ParameterizedTest(name = "fila {0}")
    @ValueSource(ints = {-1, 2, 20})
    @DisplayName("Una fila fuera de la tabla no tiene rol (valores límite)")
    void filaFueraDeLaTabla(int fila) {
        assertNull(modelo.getRol(fila));
    }

    @Test
    @DisplayName("Cambiar los roles avisa a la tabla y una lista nula la vacía")
    void cambiarRoles() {
        // Preparar
        AtomicInteger avisos = new AtomicInteger();
        modelo.addTableModelListener(e -> avisos.incrementAndGet());
        // Ejecutar
        modelo.setRoles(null);
        // Comprobar
        assertAll(
                () -> assertEquals(0, modelo.getRowCount()),
                () -> assertEquals(1, avisos.get()));
    }

    // ---- Historial ----

    @Test
    @DisplayName("Sin cambios el historial lo indica")
    void historialVacio() {
        assertAll(
                () -> assertEquals("El rol Becario no tiene cambios de permisos.",
                        ModeloTablaRolesPermisos.textoHistorial("Becario", List.of(), Map.of())),
                () -> assertEquals("El rol Becario no tiene cambios de permisos.",
                        ModeloTablaRolesPermisos.textoHistorial("Becario", null, Map.of())));
    }

    @Test
    @DisplayName("El historial muestra fecha, usuario y permisos de antes y después por su nombre")
    void historialConCambios() {
        // Preparar
        CambioPermisos cambio = new CambioPermisos(1, 5, List.of(), List.of("A", "X"), "admin", FECHA);
        // Ejecutar
        String texto = ModeloTablaRolesPermisos.textoHistorial("Técnico", List.of(cambio), Map.of("A", "Permiso A"));
        // Comprobar
        assertEquals("Cambios de permisos del rol Técnico:\n\n"
                + "09/12/2026 10:30 · admin\n"
                + "Antes: sin permisos\n"
                + "Después: Permiso A, X", texto);
    }

    @Test
    @DisplayName("Un cambio sin fecha y con listas nulas se muestra sin fallar")
    void historialSinFecha() {
        // Preparar
        CambioPermisos cambio = new CambioPermisos(1, 5, null, null, "admin", null);
        // Ejecutar y comprobar
        assertEquals("Cambios de permisos del rol T:\n\n · admin\nAntes: sin permisos\nDespués: sin permisos",
                ModeloTablaRolesPermisos.textoHistorial("T", List.of(cambio), Map.of()));
    }

    @Test
    @DisplayName("Un permiso se muestra por su nombre en las listas")
    void permisoToString() {
        assertEquals("Crear informes", new Permiso("INFORMES_CREAR", "Crear informes", "d").toString());
    }
}
