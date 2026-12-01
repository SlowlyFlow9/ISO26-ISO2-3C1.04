package informe;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import paciente.PacientesRepositorioMemoria;
import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;
import solicitud.EstadoSolicitud;
import solicitud.Prioridad;
import solicitud.SolicitudPrueba;
import solicitud.SolicitudesRepositorioMemoria;

/**
 * CU15 - Servidor: reglas de la creación de informes (D-049).
 *
 * Diseño de los casos (clases de equivalencia, valores límite y conjetura de errores):
 * | Dato               | Clase válida               | Clases no válidas                               |
 * | rol                | MEDICO                     | PACIENTE, PERSONAL_ADMINISTRATIVO, ADMINISTRADOR, sin usuario |
 * | estado solicitud   | REALIZADA                  | PENDIENTE_CITACION, CITADA, ANULADA             |
 * | solicitud          | existe y sin informe       | no existe, ya tiene informe, id nulo            |
 * | hallazgos y concl. | 1 a 2000 caracteres        | nulo, vacío, solo espacios, 2001 o más          |
 * | recomendaciones    | nulo, vacío o 1 a 2000     | 2001 o más                                      |
 * Valores límite de longitud: 1, 2000 (válidos) y 2001 (no válido). Conjetura de errores: espacios
 * alrededor del texto, informe repetido y que el informe no cambie el estado de la solicitud.
 */
class InformesServiceImplTest {

    private static final Usuario MEDICO = new Usuario("drlopez", Rol.MEDICO);
    private static final LocalDateTime FECHA = LocalDateTime.of(2026, 11, 20, 9, 0);

    private SolicitudesRepositorioMemoria solicitudes;
    private InformesRepositorioMemoria informes;
    private InformesServiceImpl servicio;

    @BeforeEach
    void setUp() {
        solicitudes = new SolicitudesRepositorioMemoria();
        informes = new InformesRepositorioMemoria();
        servicio = new InformesServiceImpl(solicitudes, informes, new PacientesRepositorioMemoria());

        solicitudes.guardar(solicitud(1, FECHA, EstadoSolicitud.REALIZADA));
        solicitudes.guardar(solicitud(2, FECHA.minusDays(2), EstadoSolicitud.REALIZADA));
        solicitudes.guardar(solicitud(3, FECHA, EstadoSolicitud.REALIZADA));
        solicitudes.guardar(solicitud(4, FECHA.minusDays(9), EstadoSolicitud.CITADA));
    }

    //Solicitud del paciente 10*id con el tipo de prueba id+100
    private static SolicitudPrueba solicitud(long id, LocalDateTime fecha, EstadoSolicitud estado) {
        return new SolicitudPrueba(id, 10 * id, 7, id + 100, "Dolor", "Descartar", Prioridad.ORDINARIA, fecha, estado);
    }

    private static DatosCreacionInforme datos(Long solicitudId, String hallazgos, String conclusion,
            String recomendaciones) {
        return new DatosCreacionInforme(solicitudId, hallazgos, conclusion, recomendaciones);
    }

    private static DatosCreacionInforme datos(long solicitudId) {
        return datos(solicitudId, "Nódulo de 4 mm", "Control en 6 meses", "Repetir TAC");
    }

    private List<Long> idsPendientes() throws SinPermisoException {
        return servicio.consultarPendientes(MEDICO).stream().map(SolicitudPendienteInforme::solicitudId).toList();
    }

    // ---- Consultar pendientes ----

    @Test
    @DisplayName("Solo se listan las solicitudes realizadas, de la más antigua a la más reciente y por id")
    void pendientesOrdenadas() throws SinPermisoException {
        assertEquals(List.of(2L, 1L, 3L), idsPendientes());
    }

    @Test
    @DisplayName("La lista no incluye datos clínicos, solo los necesarios para elegir la prueba")
    void pendienteSinDatosClinicos() throws SinPermisoException {
        assertEquals(new SolicitudPendienteInforme(2, 20, 102, FECHA.minusDays(2)),
                servicio.consultarPendientes(MEDICO).get(0));
    }

    @Test
    @DisplayName("Una solicitud sin fecha va al final de la lista")
    void sinFechaAlFinal() throws SinPermisoException {
        // Preparar
        solicitudes.guardar(solicitud(9, null, EstadoSolicitud.REALIZADA));
        // Ejecutar y comprobar
        assertEquals(List.of(2L, 1L, 3L, 9L), idsPendientes());
    }

    // ---- Crear informe ----

    @Test
    @DisplayName("Crear el informe copia el paciente y el tipo de prueba y guarda quién y cuándo")
    void crearInforme() throws SinPermisoException {
        // Preparar
        LocalDateTime antes = LocalDateTime.now();
        // Ejecutar
        InformePrueba informe = servicio.crear(MEDICO, datos(1L, "  Nódulo  ", " Control ", " Repetir TAC "));
        // Comprobar
        assertAll(
                () -> assertEquals(1, informe.id()),
                () -> assertEquals(1, informe.solicitudId()),
                () -> assertEquals(10, informe.pacienteId()),
                () -> assertEquals(101, informe.tipoPruebaId()),
                () -> assertEquals("Nódulo", informe.hallazgos()),
                () -> assertEquals("Control", informe.conclusion()),
                () -> assertEquals("Repetir TAC", informe.recomendaciones()),
                () -> assertEquals("drlopez", informe.realizadoPor()),
                () -> assertNotNull(informe.fechaCreacion()),
                () -> assertTrue(!informe.fechaCreacion().isBefore(antes)),
                () -> assertEquals(informe, informes.buscarPorSolicitud(1).orElseThrow()));
    }

    @Test
    @DisplayName("Tras crear el informe la solicitud deja de estar pendiente y su estado no cambia")
    void creadoDejaDeEstarPendiente() throws SinPermisoException {
        // Ejecutar
        servicio.crear(MEDICO, datos(2));
        // Comprobar
        assertAll(
                () -> assertEquals(List.of(1L, 3L), idsPendientes()),
                () -> assertEquals(EstadoSolicitud.REALIZADA, solicitudes.buscarPorId(2).orElseThrow().getEstado()));
    }

    @ParameterizedTest(name = "recomendaciones = \"{0}\" se guardan como null")
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    @DisplayName("Las recomendaciones son opcionales")
    void sinRecomendaciones(String recomendaciones) throws SinPermisoException {
        // Ejecutar
        InformePrueba informe = servicio.crear(MEDICO, datos(1L, "H", "C", recomendaciones));
        // Comprobar
        assertNull(informe.recomendaciones());
    }

    @ParameterizedTest(name = "textos de {0} caracteres son válidos")
    @ValueSource(ints = {1, 1999, 2000})
    @DisplayName("Los textos de 1 a 2000 caracteres se aceptan (valores límite)")
    void longitudesValidas(int longitud) throws SinPermisoException {
        // Preparar
        String texto = "a".repeat(longitud);
        // Ejecutar
        InformePrueba informe = servicio.crear(MEDICO, datos(1L, texto, texto, texto));
        // Comprobar
        assertEquals(longitud, informe.conclusion().length());
    }

    @Test
    @DisplayName("Los espacios alrededor del texto no cuentan para el máximo")
    void espaciosNoCuentan() throws SinPermisoException {
        // Preparar
        String texto = "  " + "a".repeat(InformesServiceImpl.MAXIMO_CARACTERES) + "  ";
        // Ejecutar
        InformePrueba informe = servicio.crear(MEDICO, datos(1L, texto, texto, texto));
        // Comprobar
        assertEquals(2000, informe.hallazgos().length());
    }

    // ---- Datos no válidos ----

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', nullValues = "NULO", value = {
        "sin hallazgos              | NULO | C    | Los hallazgos son obligatorios",
        "hallazgos vacíos           | ''   | C    | Los hallazgos son obligatorios",
        "hallazgos con espacios     | '  ' | C    | Los hallazgos son obligatorios",
        "sin conclusión             | H    | NULO | La conclusion es obligatoria",
        "conclusión con espacios    | H    | ' '  | La conclusion es obligatoria"
    })
    @DisplayName("Sin hallazgos o sin conclusión se rechaza y no se guarda nada")
    void textosObligatorios(String caso, String hallazgos, String conclusion, String mensaje) {
        // Ejecutar
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> servicio.crear(MEDICO, datos(1L, hallazgos, conclusion, null)));
        // Comprobar
        assertAll(
                () -> assertEquals(mensaje, e.getMessage()),
                () -> assertTrue(informes.buscarPorSolicitud(1).isEmpty()));
    }

    @ParameterizedTest(name = "{0} con 2001 caracteres")
    @ValueSource(strings = {"hallazgos", "conclusion", "recomendaciones"})
    @DisplayName("Un texto de 2001 caracteres supera el máximo (valor límite)")
    void textoDemasiadoLargo(String campo) {
        // Preparar
        String largo = "a".repeat(InformesServiceImpl.MAXIMO_CARACTERES + 1);
        DatosCreacionInforme datos = datos(1L,
                campo.equals("hallazgos") ? largo : "H",
                campo.equals("conclusion") ? largo : "C",
                campo.equals("recomendaciones") ? largo : null);
        // Ejecutar
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> servicio.crear(MEDICO, datos));
        // Comprobar
        assertAll(
                () -> assertEquals("Los textos del informe no pueden superar 2000 caracteres", e.getMessage()),
                () -> assertTrue(informes.buscarPorSolicitud(1).isEmpty()));
    }

    @Test
    @DisplayName("Sin datos o sin solicitud se rechaza")
    void sinDatosNiSolicitud() {
        assertAll(
                () -> assertEquals("Falta la solicitud que se informa",
                        assertThrows(IllegalArgumentException.class, () -> servicio.crear(MEDICO, null)).getMessage()),
                () -> assertEquals("Falta la solicitud que se informa",
                        assertThrows(IllegalArgumentException.class,
                                () -> servicio.crear(MEDICO, datos(null, "H", "C", null))).getMessage()));
    }

    // ---- Estado de la solicitud ----

    @ParameterizedTest
    @EnumSource(value = EstadoSolicitud.class, names = "REALIZADA", mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("No se puede informar una solicitud pendiente, citada o anulada")
    void soloRealizadas(EstadoSolicitud estado) {
        // Preparar
        solicitudes.guardar(solicitud(9, FECHA, estado));
        // Ejecutar
        SolicitudNoInformableException e = assertThrows(SolicitudNoInformableException.class,
                () -> servicio.crear(MEDICO, datos(9)));
        // Comprobar
        assertAll(
                () -> assertEquals("La solicitud no esta realizada", e.getMessage()),
                () -> assertTrue(informes.buscarPorSolicitud(9).isEmpty()));
    }

    @Test
    @DisplayName("No se puede crear un segundo informe de la misma solicitud")
    void segundoInforme() throws SinPermisoException {
        // Preparar
        InformePrueba primero = servicio.crear(MEDICO, datos(1));
        // Ejecutar
        SolicitudNoInformableException e = assertThrows(SolicitudNoInformableException.class,
                () -> servicio.crear(MEDICO, datos(1L, "Otro", "Otra", null)));
        // Comprobar
        assertAll(
                () -> assertEquals("La solicitud ya tiene un informe", e.getMessage()),
                () -> assertEquals(primero, informes.buscarPorSolicitud(1).orElseThrow()));
    }

    @Test
    @DisplayName("Una solicitud inexistente lanza NoSuchElementException")
    void solicitudInexistente() {
        // Ejecutar
        NoSuchElementException e = assertThrows(NoSuchElementException.class, () -> servicio.crear(MEDICO, datos(99)));
        // Comprobar
        assertEquals("Solicitud no encontrada", e.getMessage());
    }

    // ---- Permisos ----

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = "MEDICO", mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("Un usuario que no es médico recibe un error de permiso y no se guarda nada")
    void sinPermiso(Rol rol) {
        // Preparar
        Usuario otro = new Usuario("otro", rol);
        // Ejecutar y comprobar
        assertAll(
                () -> assertThrows(SinPermisoException.class, () -> servicio.consultarPendientes(otro)),
                () -> assertThrows(SinPermisoException.class, () -> servicio.crear(otro, datos(1))),
                () -> assertTrue(informes.buscarPorSolicitud(1).isEmpty()));
    }

    @Test
    @DisplayName("Sin usuario también se recibe un error de permiso")
    void sinUsuario() {
        assertAll(
                () -> assertThrows(SinPermisoException.class, () -> servicio.consultarPendientes(null)),
                () -> assertThrows(SinPermisoException.class, () -> servicio.crear(null, datos(1))));
    }

    @Test
    @DisplayName("El servicio exige sus tres repositorios")
    void repositoriosObligatorios() {
        PacientesRepositorioMemoria pacientes = new PacientesRepositorioMemoria();
        assertAll(
                () -> assertThrows(IllegalArgumentException.class,
                        () -> new InformesServiceImpl(null, informes, pacientes)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> new InformesServiceImpl(solicitudes, null, pacientes)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> new InformesServiceImpl(solicitudes, informes, null)));
    }
}
