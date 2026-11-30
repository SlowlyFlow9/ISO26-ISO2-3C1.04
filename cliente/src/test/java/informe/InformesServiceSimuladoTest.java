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
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import paciente.Rol;
import paciente.Usuario;

/**
 * CU15 - Cliente: reglas de la creación de informes en el servicio simulado (D-049).
 *
 * Casos: solo se listan las pruebas realizadas sin informe y en orden; se crea el informe de una prueba
 * realizada; se rechaza una prueba no realizada, ya informada o inexistente; se rechazan datos no válidos;
 * y solo el rol Médico puede usar el servicio.
 */
class InformesServiceSimuladoTest {

    private static final Usuario MEDICO = new Usuario("drlopez", Rol.MEDICO);
    private static final LocalDateTime FECHA = LocalDateTime.of(2026, 11, 20, 9, 0);

    private InformesServiceSimulado servicio;

    @BeforeEach
    void setUp() {
        servicio = new InformesServiceSimulado()
                .conSolicitud(new SolicitudPendienteInforme(1, 10, 5, FECHA), true)
                .conSolicitud(new SolicitudPendienteInforme(2, 20, 6, FECHA.minusDays(2)), true)
                .conSolicitud(new SolicitudPendienteInforme(3, 30, 7, FECHA), true)
                .conSolicitud(new SolicitudPendienteInforme(4, 40, 8, FECHA.minusDays(5)), false);
    }

    private static DatosCreacionInforme datos(long solicitudId) {
        return new DatosCreacionInforme(solicitudId, "Nódulo de 4 mm", "Control en 6 meses", "Repetir TAC");
    }

    private List<Long> idsPendientes() {
        return servicio.consultarPendientes(MEDICO).stream().map(SolicitudPendienteInforme::solicitudId).toList();
    }

    // ---- Consultar pendientes ----

    @Test
    @DisplayName("Solo se listan las pruebas realizadas, de la más antigua a la más reciente y por id")
    void pendientesOrdenadas() {
        assertEquals(List.of(2L, 1L, 3L), idsPendientes());
    }

    @Test
    @DisplayName("Una prueba sin fecha de solicitud va al final de la lista")
    void sinFechaAlFinal() {
        // Preparar
        servicio.conSolicitud(new SolicitudPendienteInforme(9, 90, 1, null), true);
        // Ejecutar y comprobar
        assertEquals(List.of(2L, 1L, 3L, 9L), idsPendientes());
    }

    @Test
    @DisplayName("Sin pruebas realizadas la lista está vacía")
    void sinPendientes() {
        assertTrue(new InformesServiceSimulado().consultarPendientes(MEDICO).isEmpty());
    }

    @Test
    @DisplayName("Los datos de ejemplo tienen pruebas pendientes de informe")
    void datosDeEjemplo() {
        assertEquals(3, InformesServiceSimulado.conDatosDeEjemplo().consultarPendientes(MEDICO).size());
    }

    // ---- Crear informe ----

    @Test
    @DisplayName("Crear el informe copia el paciente y el tipo de prueba y guarda quién lo hizo")
    void crearInforme() {
        // Ejecutar
        InformePrueba informe = servicio.crear(MEDICO, new DatosCreacionInforme(1, "  Nódulo  ", " Control ", " Repetir "));
        // Comprobar
        assertAll(
                () -> assertEquals(1, informe.id()),
                () -> assertEquals(1, informe.solicitudId()),
                () -> assertEquals(10, informe.pacienteId()),
                () -> assertEquals(5, informe.tipoPruebaId()),
                () -> assertEquals("Nódulo", informe.hallazgos()),
                () -> assertEquals("Control", informe.conclusion()),
                () -> assertEquals("Repetir", informe.recomendaciones()),
                () -> assertEquals("drlopez", informe.realizadoPor()),
                () -> assertNotNull(informe.fechaCreacion()));
    }

    @ParameterizedTest(name = "recomendaciones = \"{0}\" se guardan como null")
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    @DisplayName("Sin recomendaciones el informe se guarda sin ellas")
    void sinRecomendaciones(String recomendaciones) {
        // Ejecutar
        InformePrueba informe = servicio.crear(MEDICO, new DatosCreacionInforme(1, "H", "C", recomendaciones));
        // Comprobar
        assertNull(informe.recomendaciones());
    }

    @Test
    @DisplayName("Tras crear el informe la prueba deja de estar pendiente y los ids avanzan")
    void creadoDejaDeEstarPendiente() {
        // Ejecutar
        InformePrueba primero = servicio.crear(MEDICO, datos(2));
        InformePrueba segundo = servicio.crear(MEDICO, datos(3));
        // Comprobar
        assertAll(
                () -> assertEquals(List.of(1L), idsPendientes()),
                () -> assertEquals(1, primero.id()),
                () -> assertEquals(2, segundo.id()));
    }

    @Test
    @DisplayName("No se puede crear un segundo informe de la misma prueba")
    void segundoInforme() {
        // Preparar
        servicio.crear(MEDICO, datos(1));
        // Ejecutar
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> servicio.crear(MEDICO, datos(1)));
        // Comprobar
        assertEquals("La prueba no está realizada o ya tiene un informe.", e.getMessage());
    }

    @Test
    @DisplayName("No se puede informar una prueba que no está realizada")
    void pruebaNoRealizada() {
        // Ejecutar
        IllegalStateException e = assertThrows(IllegalStateException.class, () -> servicio.crear(MEDICO, datos(4)));
        // Comprobar
        assertAll(
                () -> assertEquals("La prueba no está realizada o ya tiene un informe.", e.getMessage()),
                () -> assertEquals(List.of(2L, 1L, 3L), idsPendientes()));
    }

    @Test
    @DisplayName("Una prueba inexistente lanza NoSuchElementException")
    void pruebaInexistente() {
        // Ejecutar
        NoSuchElementException e = assertThrows(NoSuchElementException.class, () -> servicio.crear(MEDICO, datos(99)));
        // Comprobar
        assertEquals("No se ha encontrado la solicitud de prueba.", e.getMessage());
    }

    @Test
    @DisplayName("Datos nulos, sin hallazgos o demasiado largos se rechazan y no se guarda nada")
    void datosNoValidos() {
        assertAll(
                () -> assertThrows(IllegalArgumentException.class, () -> servicio.crear(MEDICO, null)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> servicio.crear(MEDICO, new DatosCreacionInforme(1, " ", "C", null))),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> servicio.crear(MEDICO, new DatosCreacionInforme(1, "H", "c".repeat(2001), null))),
                () -> assertEquals(List.of(2L, 1L, 3L), idsPendientes()));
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
                () -> assertThrows(SecurityException.class, () -> servicio.consultarPendientes(otro)),
                () -> assertThrows(SecurityException.class, () -> servicio.crear(otro, datos(1))),
                () -> assertEquals(List.of(2L, 1L, 3L), idsPendientes()));
    }

    @Test
    @DisplayName("Sin usuario también se recibe un error de permiso")
    void sinUsuario() {
        // Ejecutar
        SecurityException e = assertThrows(SecurityException.class, () -> servicio.consultarPendientes(null));
        // Comprobar
        assertEquals("No tienes permiso para crear informes.", e.getMessage());
    }
}
