package informe;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import paciente.Rol;
import paciente.Usuario;

/**
 * CU16 - Cliente: consulta de informes en el servicio simulado (D-051).
 *
 * Casos: lista de un paciente del más reciente al más antiguo y sin textos; paciente sin informes;
 * paciente o informe inexistente; ids no válidos (límites 0 y -1); un informe creado en CU15 se puede
 * consultar después; y solo el rol Médico puede consultar.
 */
class InformesConsultaServiceSimuladoTest {

    private static final Usuario MEDICO = new Usuario("drlopez", Rol.MEDICO);
    private static final LocalDateTime FECHA = LocalDateTime.of(2026, 11, 30, 10, 0);

    private InformesServiceSimulado servicio;

    @BeforeEach
    void setUp() {
        servicio = new InformesServiceSimulado()
                .conInforme(informe(1, 5, 101, FECHA.minusDays(10)))
                .conInforme(informe(2, 6, 101, FECHA))
                .conInforme(informe(3, 7, 102, FECHA.minusDays(2)))
                .conInforme(informe(4, 8, 101, FECHA))
                .conPaciente(105);
    }

    private static InformePrueba informe(long id, long solicitudId, long pacienteId, LocalDateTime fecha) {
        return new InformePrueba(id, solicitudId, pacienteId, 3, "Hallazgos " + id, "Conclusión " + id, null,
                "dr.lopez", fecha);
    }

    private List<Long> idsDelPaciente(long pacienteId) {
        return servicio.listarPorPaciente(MEDICO, pacienteId).stream().map(ResumenInforme::id).toList();
    }

    // ---- Lista de un paciente ----

    @Test
    @DisplayName("Los informes de un paciente salen del más reciente al más antiguo; a igual fecha, el de mayor id")
    void listaOrdenada() {
        assertAll(
                () -> assertEquals(List.of(4L, 2L, 1L), idsDelPaciente(101)),
                () -> assertEquals(List.of(3L), idsDelPaciente(102)));
    }

    @Test
    @DisplayName("La lista lleva el resumen de cada informe, sin sus textos")
    void resumen() {
        assertEquals(new ResumenInforme(3, 7, 3, "dr.lopez", FECHA.minusDays(2)),
                servicio.listarPorPaciente(MEDICO, 102).get(0));
    }

    @Test
    @DisplayName("Un paciente sin informes devuelve una lista vacía")
    void pacienteSinInformes() {
        assertTrue(servicio.listarPorPaciente(MEDICO, 105).isEmpty());
    }

    @Test
    @DisplayName("Un paciente con solicitudes pero sin informes también existe")
    void pacienteConSolicitudes() {
        // Preparar
        servicio.conSolicitud(new SolicitudPendienteInforme(9, 106, 1, FECHA), true);
        // Ejecutar y comprobar
        assertTrue(servicio.listarPorPaciente(MEDICO, 106).isEmpty());
    }

    @Test
    @DisplayName("Un paciente que no existe lanza NoSuchElementException")
    void pacienteInexistente() {
        // Ejecutar
        NoSuchElementException e = assertThrows(NoSuchElementException.class,
                () -> servicio.listarPorPaciente(MEDICO, 999));
        // Comprobar
        assertEquals("No se ha encontrado el paciente o el informe.", e.getMessage());
    }

    // ---- Informe completo ----

    @Test
    @DisplayName("Se consulta el informe completo por su id")
    void consultarInforme() {
        assertEquals(informe(2, 6, 101, FECHA), servicio.consultar(MEDICO, 2));
    }

    @Test
    @DisplayName("Un informe que no existe lanza NoSuchElementException")
    void informeInexistente() {
        assertThrows(NoSuchElementException.class, () -> servicio.consultar(MEDICO, 99));
    }

    @ParameterizedTest(name = "id {0}")
    @ValueSource(longs = {0, -1})
    @DisplayName("Un id cero o negativo no es válido (valores límite)")
    void idNoValido(long id) {
        assertAll(
                () -> assertEquals("El identificador no es válido.", assertThrows(IllegalArgumentException.class,
                        () -> servicio.listarPorPaciente(MEDICO, id)).getMessage()),
                () -> assertThrows(IllegalArgumentException.class, () -> servicio.consultar(MEDICO, id)));
    }

    // ---- Relación con CU15 ----

    @Test
    @DisplayName("Un informe creado en CU15 aparece en la lista del paciente y se puede consultar")
    void informeCreadoEnCu15() {
        // Preparar
        servicio.conSolicitud(new SolicitudPendienteInforme(20, 102, 1, FECHA), true);
        // Ejecutar
        InformePrueba creado = servicio.crear(MEDICO, new DatosCreacionInforme(20, "H", "C", null));
        // Comprobar
        assertAll(
                () -> assertEquals(5, creado.id()),
                () -> assertEquals(List.of(5L, 3L), idsDelPaciente(102)),
                () -> assertEquals(creado, servicio.consultar(MEDICO, 5)));
    }

    @Test
    @DisplayName("Los datos de ejemplo tienen pacientes con informes y uno sin informes")
    void datosDeEjemplo() {
        // Preparar
        InformesServiceSimulado ejemplo = InformesServiceSimulado.conDatosDeEjemplo();
        // Ejecutar y comprobar
        assertAll(
                () -> assertEquals(2, ejemplo.listarPorPaciente(MEDICO, 101).size()),
                () -> assertEquals(1, ejemplo.listarPorPaciente(MEDICO, 102).size()),
                () -> assertTrue(ejemplo.listarPorPaciente(MEDICO, 105).isEmpty()),
                () -> assertEquals(3, ejemplo.consultarPendientes(MEDICO).size()));
    }

    // ---- Permisos ----

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = "MEDICO", mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("Un usuario que no es médico recibe un error de permiso")
    void sinPermiso(Rol rol) {
        // Preparar
        Usuario otro = new Usuario("otro", rol);
        // Ejecutar
        SecurityException e = assertThrows(SecurityException.class, () -> servicio.listarPorPaciente(otro, 101));
        // Comprobar
        assertAll(
                () -> assertEquals("No tienes permiso para consultar informes.", e.getMessage()),
                () -> assertThrows(SecurityException.class, () -> servicio.consultar(otro, 2)),
                () -> assertThrows(SecurityException.class, () -> servicio.consultar(null, 2)));
    }
}
