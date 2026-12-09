package permiso;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.NoSuchElementException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;
import rol.DatosRol;
import rol.RolSistema;
import rol.RolesServiceSimulado;

/**
 * CU39 - Cliente: reglas de la gestión de permisos en el servicio simulado (D-066).
 *
 * Diseño de los casos (clases de equivalencia y conjetura de errores):
 * | Dato      | Clase válida                       | Clases no válidas                                      |
 * | rol       | personalizado y activo             | básico, inactivo, inexistente, id 0 o -1               |
 * | permisos  | códigos del catálogo, lista vacía  | nula, con null, con un código que no existe, sin cambios |
 * | usuario   | ADMINISTRADOR                      | PACIENTE, MEDICO, PERSONAL_ADMINISTRATIVO, sin usuario |
 * Conjetura de errores: permisos repetidos o desordenados, y que un intento rechazado no deje rastro en el historial.
 */
class PermisosServiceSimuladoTest {

    private static final Usuario ADMINISTRADOR = new Usuario("admin", Rol.ADMINISTRADOR);

    private PermisosServiceSimulado servicio;
    private RolSistema tecnico;
    private RolSistema becario;
    private RolSistema medico;

    @BeforeEach
    void setUp() throws SinPermisoException {
        RolesServiceSimulado roles = new RolesServiceSimulado();
        tecnico = roles.crear(ADMINISTRADOR, new DatosRol("Técnico", "Realiza pruebas"));
        becario = roles.crear(ADMINISTRADOR, new DatosRol("Becario", "Rol antiguo"));
        roles.desactivar(ADMINISTRADOR, becario.id());
        medico = roles.listar(ADMINISTRADOR).stream().filter(r -> r.nombre().equals("MEDICO")).findFirst().orElseThrow();
        servicio = new PermisosServiceSimulado(roles).conPermisos(tecnico.id(), List.of("PRUEBAS_REALIZAR"));
    }

    private List<String> asignar(String... permisos) {
        return servicio.asignarPermisos(ADMINISTRADOR, tecnico.id(), new DatosPermisos(Arrays.asList(permisos)));
    }

    // ---- Consultas ----

    @Test
    @DisplayName("El catálogo tiene los 11 permisos con código, nombre y descripción")
    void catalogo() {
        // Ejecutar
        List<Permiso> catalogo = servicio.consultarCatalogo(ADMINISTRADOR);
        // Comprobar
        assertAll(
                () -> assertEquals(11, catalogo.size()),
                () -> assertTrue(catalogo.stream().allMatch(p -> p.codigo() != null && p.nombre() != null
                        && p.descripcion() != null)),
                () -> assertEquals("CITAS_PROPIAS_CONSULTAR", catalogo.get(0).codigo()));
    }

    @Test
    @DisplayName("Un rol básico tiene sus permisos fijos y uno personalizado, los asignados")
    void permisosDeRol() {
        assertAll(
                () -> assertEquals(List.of("SOLICITUDES_PRESCRIBIR", "PRUEBAS_REALIZAR", "INFORMES_CREAR",
                        "INFORMES_CONSULTAR"), servicio.consultarPermisosDeRol(ADMINISTRADOR, medico.id())),
                () -> assertEquals(List.of("PRUEBAS_REALIZAR"),
                        servicio.consultarPermisosDeRol(ADMINISTRADOR, tecnico.id())),
                () -> assertTrue(servicio.consultarPermisosDeRol(ADMINISTRADOR, becario.id()).isEmpty()));
    }

    @Test
    @DisplayName("Todos los permisos fijos de los roles básicos existen en el catálogo")
    void permisosBasicosEnCatalogo() {
        // Preparar
        List<String> codigos = PermisosServiceSimulado.CATALOGO.stream().map(Permiso::codigo).toList();
        // Ejecutar y comprobar
        assertAll(
                () -> assertEquals(4, PermisosServiceSimulado.PERMISOS_BASICOS.size()),
                () -> assertTrue(PermisosServiceSimulado.PERMISOS_BASICOS.values().stream()
                        .allMatch(codigos::containsAll)));
    }

    // ---- Asignar ----

    @Test
    @DisplayName("Asignar sustituye los permisos, quita los repetidos y los ordena como el catálogo")
    void asignarPermisos() {
        // Ejecutar
        List<String> asignados = asignar("INFORMES_CONSULTAR", "PRUEBAS_REALIZAR", "INFORMES_CONSULTAR");
        // Comprobar
        assertAll(
                () -> assertEquals(List.of("PRUEBAS_REALIZAR", "INFORMES_CONSULTAR"), asignados),
                () -> assertEquals(asignados, servicio.consultarPermisosDeRol(ADMINISTRADOR, tecnico.id())));
    }

    @Test
    @DisplayName("La lista vacía retira todos los permisos del rol")
    void retirarTodos() {
        assertTrue(asignar().isEmpty());
    }

    @Test
    @DisplayName("Cada cambio queda en el historial, del más reciente al más antiguo")
    void historial() {
        // Preparar
        asignar("PRUEBAS_REALIZAR", "INFORMES_CONSULTAR");
        asignar();
        // Ejecutar
        List<CambioPermisos> cambios = servicio.consultarHistorial(ADMINISTRADOR, tecnico.id());
        // Comprobar
        CambioPermisos ultimo = cambios.get(0);
        assertAll(
                () -> assertEquals(2, cambios.size()),
                () -> assertEquals(List.of("PRUEBAS_REALIZAR", "INFORMES_CONSULTAR"), ultimo.permisosAnteriores()),
                () -> assertTrue(ultimo.permisosNuevos().isEmpty()),
                () -> assertEquals("admin", ultimo.realizadoPor()),
                () -> assertNotNull(ultimo.fechaCambio()),
                () -> assertEquals(List.of("PRUEBAS_REALIZAR"), cambios.get(1).permisosAnteriores()),
                () -> assertTrue(servicio.consultarHistorial(ADMINISTRADOR, medico.id()).isEmpty()));
    }

    // ---- Rechazos ----

    @Test
    @DisplayName("Los permisos de un rol básico o inactivo no se pueden modificar")
    void rolProtegido() {
        assertAll(
                () -> assertEquals("Los permisos de un rol básico o inactivo no se pueden modificar.",
                        assertThrows(IllegalStateException.class, () -> servicio.asignarPermisos(ADMINISTRADOR,
                                medico.id(), new DatosPermisos(List.of()))).getMessage()),
                () -> assertThrows(IllegalStateException.class, () -> servicio.asignarPermisos(ADMINISTRADOR,
                        becario.id(), new DatosPermisos(List.of("PRUEBAS_REALIZAR")))));
    }

    @Test
    @DisplayName("Una lista nula, con null, con un permiso que no existe o sin cambios se rechaza sin dejar rastro")
    void permisosNoValidos() {
        // Preparar
        List<String> conNull = new ArrayList<>();
        conNull.add(null);
        // Ejecutar y comprobar
        assertAll(
                () -> assertThrows(IllegalArgumentException.class,
                        () -> servicio.asignarPermisos(ADMINISTRADOR, tecnico.id(), null)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> servicio.asignarPermisos(ADMINISTRADOR, tecnico.id(), new DatosPermisos(null))),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> servicio.asignarPermisos(ADMINISTRADOR, tecnico.id(), new DatosPermisos(conNull))),
                () -> assertThrows(IllegalArgumentException.class, () -> asignar("VOLAR")),
                () -> assertThrows(IllegalArgumentException.class, () -> asignar("PRUEBAS_REALIZAR")),
                () -> assertTrue(servicio.consultarHistorial(ADMINISTRADOR, tecnico.id()).isEmpty()));
    }

    @Test
    @DisplayName("Un rol que no existe lanza NoSuchElementException")
    void rolInexistente() {
        // Ejecutar
        NoSuchElementException e = assertThrows(NoSuchElementException.class,
                () -> servicio.consultarPermisosDeRol(ADMINISTRADOR, 99));
        // Comprobar
        assertEquals("No se ha encontrado el rol.", e.getMessage());
    }

    @ParameterizedTest(name = "rolId {0}")
    @ValueSource(longs = {0, -1})
    @DisplayName("Un id de rol cero o negativo no es válido (valores límite)")
    void idNoValido(long rolId) {
        assertThrows(IllegalArgumentException.class, () -> servicio.consultarHistorial(ADMINISTRADOR, rolId));
    }

    // ---- Permisos ----

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = "ADMINISTRADOR", mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("Un usuario que no es administrador recibe un error de permiso")
    void sinPermiso(Rol rol) {
        // Preparar
        Usuario otro = new Usuario("otro", rol);
        // Ejecutar y comprobar
        assertAll(
                () -> assertEquals("No tienes permiso para gestionar permisos.",
                        assertThrows(SecurityException.class, () -> servicio.consultarCatalogo(otro)).getMessage()),
                () -> assertThrows(SecurityException.class, () -> servicio.consultarPermisosDeRol(otro, tecnico.id())),
                () -> assertThrows(SecurityException.class,
                        () -> servicio.asignarPermisos(otro, tecnico.id(), new DatosPermisos(List.of()))),
                () -> assertThrows(SecurityException.class, () -> servicio.consultarHistorial(otro, tecnico.id())),
                () -> assertThrows(SecurityException.class, () -> servicio.consultarCatalogo(null)));
    }

    @Test
    @DisplayName("Un administrador sin nombre no puede leer los roles de CU38 y recibe un error de permiso")
    void administradorSinNombre() {
        assertThrows(SecurityException.class,
                () -> servicio.consultarPermisosDeRol(new Usuario(" ", Rol.ADMINISTRADOR), tecnico.id()));
    }

    @Test
    @DisplayName("El servicio exige el servicio de roles de CU38")
    void exigeRoles() {
        assertThrows(IllegalArgumentException.class, () -> new PermisosServiceSimulado(null));
    }
}
