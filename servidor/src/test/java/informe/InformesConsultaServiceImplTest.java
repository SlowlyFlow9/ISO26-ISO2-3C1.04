package informe;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import paciente.Paciente;
import paciente.PacientesRepositorioMemoria;
import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;
import solicitud.EstadoSolicitud;
import solicitud.Prioridad;
import solicitud.SolicitudPrueba;
import solicitud.SolicitudesRepositorioMemoria;

/**
 * CU16 - Servidor: reglas de la consulta de informes (D-051).
 *
 * Diseño de los casos (clases de equivalencia, valores límite y conjetura de errores):
 * | Dato          | Clase válida                    | Clases no válidas                                  |
 * | rol           | MEDICO                          | PACIENTE, PERSONAL_ADMINISTRATIVO, ADMINISTRADOR, sin usuario |
 * | pacienteId    | paciente existente (con o sin informes) | 0 y -1 (límites), paciente inexistente     |
 * | informeId     | informe existente               | 0 y -1 (límites), informe inexistente              |
 * Conjetura de errores: informes de otros pacientes en la lista, misma fecha de creación, que la
 * lista no lleve los textos y que un informe recién creado en CU15 se pueda consultar.
 */
class InformesConsultaServiceImplTest {

    private static final Usuario MEDICO = new Usuario("drlopez", Rol.MEDICO);
    private static final LocalDateTime FECHA = LocalDateTime.of(2026, 11, 30, 10, 0);

    private PacientesRepositorioMemoria pacientes;
    private SolicitudesRepositorioMemoria solicitudes;
    private InformesRepositorioMemoria informes;
    private InformesServiceImpl servicio;
    private long ana;
    private long luis;
    private long sinInformes;

    @BeforeEach
    void setUp() {
        pacientes = new PacientesRepositorioMemoria();
        solicitudes = new SolicitudesRepositorioMemoria();
        informes = new InformesRepositorioMemoria();
        servicio = new InformesServiceImpl(solicitudes, informes, pacientes);

        ana = paciente("11111111H");
        luis = paciente("22222222J");
        sinInformes = paciente("33333333P");

        informes.guardar(informe(ana, 5, FECHA.minusDays(10)));
        informes.guardar(informe(luis, 6, FECHA.minusDays(2)));
        informes.guardar(informe(ana, 7, FECHA));
        informes.guardar(informe(ana, 8, FECHA));
    }

    private long paciente(String dni) {
        Paciente p = new Paciente();
        p.setNombre("Paciente");
        p.setApellidos(dni);
        p.setDni(dni);
        p.setFechaNacimiento(LocalDate.of(2000, 1, 1));
        p.setTelefono("600123456");
        p.setActivo(true);
        p.setFechaAlta(LocalDate.of(2026, 11, 1));
        return pacientes.guardar(p).getId();
    }

    //Informe ya guardado de un paciente; el id lo asigna el repositorio (1, 2, 3...)
    private static InformePrueba informe(long pacienteId, long solicitudId, LocalDateTime fecha) {
        return new InformePrueba(0, solicitudId, pacienteId, 3, "Hallazgos " + solicitudId,
                "Conclusión " + solicitudId, null, "dr.lopez", fecha);
    }

    private List<Long> idsDe(long pacienteId) throws SinPermisoException {
        return servicio.listarPorPaciente(MEDICO, pacienteId).stream().map(ResumenInforme::id).toList();
    }

    // ---- Lista de informes de un paciente ----

    @Test
    @DisplayName("Solo se listan los informes del paciente, del más reciente al más antiguo y, a igual fecha, por id")
    void listaOrdenada() throws SinPermisoException {
        assertAll(
                () -> assertEquals(List.of(4L, 3L, 1L), idsDe(ana)),
                () -> assertEquals(List.of(2L), idsDe(luis)));
    }

    @Test
    @DisplayName("La lista lleva el resumen de cada informe, sin los textos")
    void resumenSinTextos() throws SinPermisoException {
        assertEquals(new ResumenInforme(2, 6, 3, "dr.lopez", FECHA.minusDays(2)),
                servicio.listarPorPaciente(MEDICO, luis).get(0));
    }

    @Test
    @DisplayName("Un paciente existente sin informes devuelve una lista vacía")
    void pacienteSinInformes() throws SinPermisoException {
        assertTrue(servicio.listarPorPaciente(MEDICO, sinInformes).isEmpty());
    }

    @Test
    @DisplayName("Un paciente que no existe lanza NoSuchElementException aunque tenga informes guardados")
    void pacienteInexistente() {
        // Preparar: un informe de un paciente que no está en el repositorio de pacientes
        informes.guardar(informe(99, 9, FECHA));
        // Ejecutar
        NoSuchElementException e = assertThrows(NoSuchElementException.class,
                () -> servicio.listarPorPaciente(MEDICO, 99));
        // Comprobar
        assertEquals("Paciente no encontrado", e.getMessage());
    }

    // ---- Informe completo ----

    @Test
    @DisplayName("Se consulta el informe completo con sus hallazgos, conclusión y recomendaciones")
    void consultarInforme() throws SinPermisoException {
        // Ejecutar
        InformePrueba informe = servicio.consultar(MEDICO, 3);
        // Comprobar
        assertAll(
                () -> assertEquals(3, informe.id()),
                () -> assertEquals(7, informe.solicitudId()),
                () -> assertEquals(ana, informe.pacienteId()),
                () -> assertEquals("Hallazgos 7", informe.hallazgos()),
                () -> assertEquals("Conclusión 7", informe.conclusion()));
    }

    @Test
    @DisplayName("Un informe que no existe lanza NoSuchElementException")
    void informeInexistente() {
        // Ejecutar
        NoSuchElementException e = assertThrows(NoSuchElementException.class, () -> servicio.consultar(MEDICO, 99));
        // Comprobar
        assertEquals("Informe no encontrado", e.getMessage());
    }

    @ParameterizedTest(name = "id {0}")
    @ValueSource(longs = {0, -1, Long.MIN_VALUE})
    @DisplayName("Un id de paciente o de informe cero o negativo no es válido (valores límite)")
    void idNoValido(long id) {
        assertAll(
                () -> assertEquals("El identificador debe ser positivo", assertThrows(IllegalArgumentException.class,
                        () -> servicio.listarPorPaciente(MEDICO, id)).getMessage()),
                () -> assertThrows(IllegalArgumentException.class, () -> servicio.consultar(MEDICO, id)));
    }

    // ---- Relación con CU15 ----

    @Test
    @DisplayName("Un informe creado en CU15 aparece primero en la lista del paciente y se puede consultar")
    void informeCreadoEnCu15() throws SinPermisoException {
        // Preparar
        solicitudes.guardar(new SolicitudPrueba(20, luis, 7, 4, "Tos", "Neumonía",
                Prioridad.URGENTE, FECHA, EstadoSolicitud.REALIZADA));
        // Ejecutar
        InformePrueba creado = servicio.crear(MEDICO, new DatosCreacionInforme(20L, "Condensación", "Neumonía", null));
        // Comprobar
        assertAll(
                () -> assertEquals(List.of(creado.id(), 2L), idsDe(luis)),
                () -> assertEquals(creado, servicio.consultar(MEDICO, creado.id())));
    }

    // ---- Permisos ----

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = "MEDICO", mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("Un usuario que no es médico recibe un error de permiso")
    void sinPermiso(Rol rol) {
        // Preparar
        Usuario otro = new Usuario("otro", rol);
        // Ejecutar y comprobar
        assertAll(
                () -> assertThrows(SinPermisoException.class, () -> servicio.listarPorPaciente(otro, ana)),
                () -> assertThrows(SinPermisoException.class, () -> servicio.consultar(otro, 1)));
    }

    @Test
    @DisplayName("Sin usuario también se recibe un error de permiso, antes de comprobar el id")
    void sinUsuario() {
        assertAll(
                () -> assertThrows(SinPermisoException.class, () -> servicio.listarPorPaciente(null, 0)),
                () -> assertThrows(SinPermisoException.class, () -> servicio.consultar(null, 1)));
    }

    // ---- Resumen ----

    @Test
    @DisplayName("ResumenInforme.de copia los datos del informe sin los textos")
    void resumenDe() {
        // Preparar
        InformePrueba informe = new InformePrueba(4, 8, ana, 3, "H", "C", "R", "dr.lopez", FECHA);
        // Ejecutar y comprobar
        assertEquals(new ResumenInforme(4, 8, 3, "dr.lopez", FECHA), ResumenInforme.de(informe));
    }
}
