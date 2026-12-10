package permiso;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.NoSuchElementException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;
import rol.RolSistema;
import rol.RolesRepositorioMemoria;

/**
 * CU39 - Servidor: reglas de la gestión de permisos (D-066).
 *
 * Diseño de los casos (clases de equivalencia, valores límite y conjetura de errores):
 * | Dato      | Clase válida                        | Clases no válidas                                        |
 * | usuario   | ADMINISTRADOR                       | PACIENTE, MEDICO, PERSONAL_ADMINISTRATIVO, sin usuario   |
 * | rol       | personalizado y activo              | básico (409), inactivo (409), inexistente (404), id 0 y -1 (400) |
 * | permisos  | códigos del catálogo; lista vacía   | nula, con null, código inexistente, igual a la actual    |
 * Conjetura de errores: códigos repetidos o desordenados, un intento rechazado no cambia nada ni deja
 * historial, y los permisos del rol básico no dependen del repositorio de permisos.
 */
class PermisosServiceImplTest {

    private static final Usuario ADMINISTRADOR = new Usuario("admin", Rol.ADMINISTRADOR);
    private static final long MEDICO = 2;

    private RolesRepositorioMemoria roles;
    private PermisosRepositorioMemoria permisos;
    private PermisosServiceImpl servicio;
    private long tecnico;
    private long becario;

    @BeforeEach
    void setUp() {
        roles = new RolesRepositorioMemoria();
        permisos = new PermisosRepositorioMemoria();
        servicio = new PermisosServiceImpl(roles, permisos);

        tecnico = roles.guardar(rol("Técnico", true)).id();
        becario = roles.guardar(rol("Becario", false)).id();
        permisos.guardar(tecnico, List.of("PRUEBAS_REALIZAR"));
    }

    private static RolSistema rol(String nombre, boolean activo) {
        return new RolSistema(0, nombre, "Rol personalizado", activo, false, "admin", LocalDateTime.now());
    }

    private List<String> asignar(String... codigos) throws SinPermisoException {
        return servicio.asignarPermisos(ADMINISTRADOR, tecnico, new DatosPermisos(Arrays.asList(codigos)));
    }

    // ---- Consultas ----

    @Test
    @DisplayName("El catálogo devuelve todos los permisos del sistema")
    void catalogo() throws SinPermisoException {
        assertSame(Permiso.CATALOGO, servicio.consultarCatalogo(ADMINISTRADOR));
    }

    @Test
    @DisplayName("Un rol básico tiene sus permisos fijos, aunque se haya guardado otra cosa en el repositorio")
    void permisosRolBasico() throws SinPermisoException {
        // Preparar
        permisos.guardar(MEDICO, List.of("AUDITORIA_CONSULTAR"));
        // Ejecutar y comprobar
        assertEquals(Permiso.PERMISOS_BASICOS.get("MEDICO"), servicio.consultarPermisosDeRol(ADMINISTRADOR, MEDICO));
    }

    @Test
    @DisplayName("Un rol personalizado tiene los permisos asignados, o ninguno")
    void permisosRolPersonalizado() throws SinPermisoException {
        assertAll(
                () -> assertEquals(List.of("PRUEBAS_REALIZAR"), servicio.consultarPermisosDeRol(ADMINISTRADOR, tecnico)),
                () -> assertTrue(servicio.consultarPermisosDeRol(ADMINISTRADOR, becario).isEmpty()));
    }

    // ---- Asignar ----

    @Test
    @DisplayName("Asignar sustituye los permisos, quita los repetidos y los ordena como el catálogo")
    void asignarPermisos() throws SinPermisoException {
        // Ejecutar
        List<String> asignados = asignar("INFORMES_CONSULTAR", "PRUEBAS_REALIZAR", "INFORMES_CONSULTAR");
        // Comprobar
        assertAll(
                () -> assertEquals(List.of("PRUEBAS_REALIZAR", "INFORMES_CONSULTAR"), asignados),
                () -> assertEquals(asignados, permisos.permisosDe(tecnico)));
    }

    @Test
    @DisplayName("La lista vacía retira todos los permisos del rol")
    void retirarTodos() throws SinPermisoException {
        assertAll(
                () -> assertTrue(asignar().isEmpty()),
                () -> assertTrue(servicio.consultarPermisosDeRol(ADMINISTRADOR, tecnico).isEmpty()));
    }

    @Test
    @DisplayName("Cada cambio queda en el historial con los permisos de antes y de después, quién y cuándo")
    void historial() throws SinPermisoException {
        // Preparar
        asignar("PRUEBAS_REALIZAR", "INFORMES_CONSULTAR");
        asignar();
        // Ejecutar
        List<CambioPermisos> cambios = servicio.consultarHistorial(ADMINISTRADOR, tecnico);
        // Comprobar
        CambioPermisos ultimo = cambios.get(0);
        assertAll(
                () -> assertEquals(2, cambios.size()),
                () -> assertEquals(tecnico, ultimo.rolId()),
                () -> assertEquals(List.of("PRUEBAS_REALIZAR", "INFORMES_CONSULTAR"), ultimo.permisosAnteriores()),
                () -> assertTrue(ultimo.permisosNuevos().isEmpty()),
                () -> assertEquals("admin", ultimo.realizadoPor()),
                () -> assertNotNull(ultimo.fechaCambio()),
                () -> assertEquals(List.of("PRUEBAS_REALIZAR"), cambios.get(1).permisosAnteriores()),
                () -> assertTrue(servicio.consultarHistorial(ADMINISTRADOR, MEDICO).isEmpty()));
    }

    // ---- Roles que no se pueden modificar ----

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', value = {
        "básico   | Los permisos de un rol basico no se pueden modificar",
        "inactivo | Los permisos de un rol inactivo no se pueden modificar"
    })
    @DisplayName("Los permisos de un rol básico o inactivo no se pueden modificar")
    void rolNoModificable(String tipo, String mensaje) {
        // Preparar
        long rolId = tipo.equals("básico") ? MEDICO : becario;
        // Ejecutar
        PermisosNoModificablesException e = assertThrows(PermisosNoModificablesException.class,
                () -> servicio.asignarPermisos(ADMINISTRADOR, rolId, new DatosPermisos(List.of("PRUEBAS_REALIZAR"))));
        // Comprobar
        assertAll(
                () -> assertEquals(mensaje, e.getMessage()),
                () -> assertTrue(permisos.historial(rolId).isEmpty()));
    }

    // ---- Permisos no válidos ----

    @Test
    @DisplayName("Sin datos o sin lista de permisos se rechaza")
    void sinDatos() {
        assertAll(
                () -> assertEquals("Faltan los permisos que se asignan", assertThrows(IllegalArgumentException.class,
                        () -> servicio.asignarPermisos(ADMINISTRADOR, tecnico, null)).getMessage()),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> servicio.asignarPermisos(ADMINISTRADOR, tecnico, new DatosPermisos(null))));
    }

    @Test
    @DisplayName("Una lista con un permiso nulo se rechaza")
    void permisoNulo() {
        // Preparar
        List<String> conNull = new ArrayList<>(List.of("PRUEBAS_REALIZAR"));
        conNull.add(null);
        // Ejecutar
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> servicio.asignarPermisos(ADMINISTRADOR, tecnico, new DatosPermisos(conNull)));
        // Comprobar
        assertEquals("La lista de permisos contiene un permiso vacio", e.getMessage());
    }

    @ParameterizedTest(name = "\"{0}\"")
    @ValueSource(strings = {"VOLAR", "informes_crear", ""})
    @DisplayName("Un permiso que no está en el catálogo se rechaza y no cambia nada")
    void permisoInexistente(String codigo) {
        // Ejecutar
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> asignar("INFORMES_CONSULTAR", codigo));
        // Comprobar
        assertAll(
                () -> assertEquals("El permiso " + codigo + " no existe en el catalogo", e.getMessage()),
                () -> assertEquals(List.of("PRUEBAS_REALIZAR"), permisos.permisosDe(tecnico)),
                () -> assertTrue(permisos.historial(tecnico).isEmpty()));
    }

    @Test
    @DisplayName("Asignar los mismos permisos, aunque estén repetidos, se rechaza por no haber cambios")
    void sinCambios() {
        // Ejecutar
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> asignar("PRUEBAS_REALIZAR", "PRUEBAS_REALIZAR"));
        // Comprobar
        assertAll(
                () -> assertEquals("Los permisos son iguales a los actuales", e.getMessage()),
                () -> assertTrue(permisos.historial(tecnico).isEmpty()));
    }

    // ---- Roles inexistentes e ids ----

    @Test
    @DisplayName("Un rol que no existe lanza NoSuchElementException en todas las operaciones")
    void rolInexistente() {
        assertAll(
                () -> assertEquals("Rol no encontrado", assertThrows(NoSuchElementException.class,
                        () -> servicio.consultarPermisosDeRol(ADMINISTRADOR, 99)).getMessage()),
                () -> assertThrows(NoSuchElementException.class,
                        () -> servicio.asignarPermisos(ADMINISTRADOR, 99, new DatosPermisos(List.of()))),
                () -> assertThrows(NoSuchElementException.class, () -> servicio.consultarHistorial(ADMINISTRADOR, 99)));
    }

    @ParameterizedTest(name = "rolId {0}")
    @ValueSource(longs = {0, -1, Long.MIN_VALUE})
    @DisplayName("Un id de rol cero o negativo no es válido (valores límite)")
    void idNoValido(long rolId) {
        assertAll(
                () -> assertEquals("El identificador del rol debe ser positivo", assertThrows(
                        IllegalArgumentException.class, () -> servicio.consultarPermisosDeRol(ADMINISTRADOR, rolId))
                        .getMessage()),
                () -> assertThrows(IllegalArgumentException.class, () -> servicio.consultarHistorial(ADMINISTRADOR, rolId)));
    }

    // ---- Permisos del usuario ----

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = "ADMINISTRADOR", mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("Un usuario que no es administrador recibe un error de permiso y no cambia nada")
    void sinPermiso(Rol rol) {
        // Preparar
        Usuario otro = new Usuario("otro", rol);
        // Ejecutar y comprobar
        assertAll(
                () -> assertThrows(SinPermisoException.class, () -> servicio.consultarCatalogo(otro)),
                () -> assertThrows(SinPermisoException.class, () -> servicio.consultarPermisosDeRol(otro, tecnico)),
                () -> assertThrows(SinPermisoException.class,
                        () -> servicio.asignarPermisos(otro, tecnico, new DatosPermisos(List.of()))),
                () -> assertThrows(SinPermisoException.class, () -> servicio.consultarHistorial(otro, tecnico)),
                () -> assertEquals(List.of("PRUEBAS_REALIZAR"), permisos.permisosDe(tecnico)));
    }

    @Test
    @DisplayName("Sin usuario se recibe un error de permiso antes de comprobar el rol")
    void sinUsuario() {
        assertThrows(SinPermisoException.class, () -> servicio.consultarPermisosDeRol(null, 0));
    }

    @Test
    @DisplayName("El servicio exige sus dos repositorios")
    void repositoriosObligatorios() {
        assertAll(
                () -> assertThrows(IllegalArgumentException.class, () -> new PermisosServiceImpl(null, permisos)),
                () -> assertThrows(IllegalArgumentException.class, () -> new PermisosServiceImpl(roles, null)));
    }
}
