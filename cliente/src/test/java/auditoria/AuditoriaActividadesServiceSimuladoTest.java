package auditoria;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import paciente.Rol;
import paciente.Usuario;

/**
 * CU40 - Cliente: consulta de actividades en el servicio simulado (D-067).
 *
 * Diseño de los casos (clases de equivalencia, valores límite y conjetura de errores):
 * | Filtro   | Clases                                                   | Valores límite                         |
 * | usuario  | sin filtro, existente (sin distinguir mayúsculas), inexistente |                                  |
 * | recurso  | sin filtro, existente, inexistente                       |                                        |
 * | fechas   | solo desde, solo hasta, intervalo, desde posterior a hasta | el mismo día (incluido) y el día anterior y siguiente |
 * | usuario que consulta | ADMINISTRADOR; resto de roles y sin usuario |                                       |
 * Conjetura de errores: misma fecha y hora (ordenar por id), actividad sin fecha y filtros combinados.
 */
class AuditoriaActividadesServiceSimuladoTest {

    private static final Usuario ADMINISTRADOR = new Usuario("admin", Rol.ADMINISTRADOR);
    private static final LocalDateTime DIA_9 = LocalDateTime.of(2026, 12, 9, 10, 0);

    private AuditoriaActividadesServiceSimulado servicio;

    @BeforeEach
    void setUp() {
        servicio = new AuditoriaActividadesServiceSimulado()
                .conActividad(actividad(1, "lucia", "/pacientes", DIA_9.minusDays(2)))
                .conActividad(actividad(2, "lucia", "/citas", DIA_9.minusDays(1)))
                .conActividad(actividad(3, "dr.lopez", "/informes", DIA_9))
                .conActividad(actividad(4, "admin", "/pacientes", DIA_9))
                .conActividad(actividad(5, "admin", "/roles", DIA_9.plusDays(1)));
    }

    private static ActividadUsuario actividad(long id, String usuario, String recurso, LocalDateTime fecha) {
        return new ActividadUsuario(id, usuario, "ROL", fecha, OperacionActividad.ALTA, recurso, null,
                ResultadoActividad.CORRECTA);
    }

    private List<Long> ids(FiltroActividades filtro) {
        return servicio.consultar(ADMINISTRADOR, filtro).stream().map(ActividadUsuario::id).toList();
    }

    // ---- Orden ----

    @Test
    @DisplayName("Sin filtros devuelve todas, de la más reciente a la más antigua y, a igual fecha, por id")
    void todasOrdenadas() {
        assertAll(
                () -> assertEquals(List.of(5L, 4L, 3L, 2L, 1L), ids(FiltroActividades.sinFiltros())),
                () -> assertEquals(List.of(5L, 4L, 3L, 2L, 1L), ids(null)));
    }

    @Test
    @DisplayName("Una actividad sin fecha va al final y no pasa los filtros de fecha")
    void actividadSinFecha() {
        // Preparar
        servicio.conActividad(actividad(9, "otro", "/x", null));
        // Ejecutar y comprobar
        assertAll(
                () -> assertEquals(9L, ids(null).get(5)),
                () -> assertTrue(ids(new FiltroActividades("otro", null, LocalDate.of(2026, 1, 1), null)).isEmpty()),
                () -> assertTrue(ids(new FiltroActividades("otro", null, null, LocalDate.of(2027, 1, 1))).isEmpty()));
    }

    // ---- Filtros ----

    @ParameterizedTest(name = "usuario \"{0}\"")
    @CsvSource({"lucia, 2", "LUCIA, 2", "Admin, 2", "nadie, 0"})
    @DisplayName("El filtro por usuario no distingue mayúsculas")
    void filtroUsuario(String usuario, int esperadas) {
        assertEquals(esperadas, ids(new FiltroActividades(usuario, null, null, null)).size());
    }

    @Test
    @DisplayName("El filtro por recurso devuelve solo las actividades de ese recurso")
    void filtroRecurso() {
        assertAll(
                () -> assertEquals(List.of(4L, 1L), ids(new FiltroActividades(null, "/pacientes", null, null))),
                () -> assertTrue(ids(new FiltroActividades(null, "/nada", null, null)).isEmpty()));
    }

    @ParameterizedTest(name = "desde {0} hasta {1}")
    @CsvSource({
        "2026-12-09, 2026-12-09, '4,3'",
        "2026-12-08, 2026-12-09, '4,3,2'",
        "2026-12-10, ,           '5'",
        ",           2026-12-07, '1'",
        "2026-12-11, ,           ''"
    })
    @DisplayName("El filtro por fechas incluye los dos extremos (valores límite)")
    void filtroFechas(LocalDate desde, LocalDate hasta, String esperados) {
        // Preparar
        List<Long> esperadosIds = esperados.isBlank() ? List.of()
                : java.util.Arrays.stream(esperados.split(",")).map(Long::valueOf).toList();
        // Ejecutar y comprobar
        assertEquals(esperadosIds, ids(new FiltroActividades(null, null, desde, hasta)));
    }

    @Test
    @DisplayName("Los filtros se combinan entre sí")
    void filtrosCombinados() {
        assertEquals(List.of(4L), ids(new FiltroActividades("admin", "/pacientes",
                LocalDate.of(2026, 12, 9), LocalDate.of(2026, 12, 9))));
    }

    @Test
    @DisplayName("Desde posterior a hasta se rechaza")
    void desdePosterior() {
        // Ejecutar
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> servicio.consultar(
                ADMINISTRADOR, new FiltroActividades(null, null, LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 9))));
        // Comprobar
        assertEquals("Los filtros de la consulta no son válidos.", e.getMessage());
    }

    // ---- Permisos y datos de ejemplo ----

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = "ADMINISTRADOR", mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("Un usuario que no es administrador recibe un error de permiso")
    void sinPermiso(Rol rol) {
        // Ejecutar
        SecurityException e = assertThrows(SecurityException.class,
                () -> servicio.consultar(new Usuario("otro", rol), null));
        // Comprobar
        assertEquals("No tienes permiso para consultar la auditoría de actividades.", e.getMessage());
    }

    @Test
    @DisplayName("Sin usuario también se recibe un error de permiso")
    void sinUsuario() {
        assertThrows(SecurityException.class, () -> servicio.consultar(null, null));
    }

    @Test
    @DisplayName("Los datos de ejemplo tienen altas, modificaciones, bajas y una actividad denegada")
    void datosDeEjemplo() {
        // Ejecutar
        List<ActividadUsuario> ejemplo = AuditoriaActividadesServiceSimulado.conDatosDeEjemplo()
                .consultar(ADMINISTRADOR, null);
        // Comprobar
        assertAll(
                () -> assertEquals(5, ejemplo.size()),
                () -> assertTrue(ejemplo.stream().anyMatch(a -> a.operacion() == OperacionActividad.BAJA)),
                () -> assertTrue(ejemplo.stream().anyMatch(a -> a.resultado() == ResultadoActividad.DENEGADA)));
    }
}
