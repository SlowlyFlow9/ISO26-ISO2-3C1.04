package auditoria;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

/**
 * CU40 - Servidor: registro y consulta de las actividades de los usuarios (D-067).
 *
 * Diseño de los casos (clases de equivalencia, valores límite y conjetura de errores):
 * | Dato             | Clases válidas                              | Clases no válidas o que no se registran       |
 * | método y código  | POST/PUT/DELETE con 2xx o 403               | GET, 400, 404, 409, 500, ruta vacía           |
 * | usuario y rol    | informados                                  | nulos o vacíos (se guardan como desconocidos) |
 * | ruta             | sin id, con id, con id y acción             | id 0 o demasiado grande (no es un id)         |
 * | filtro           | sin filtro, usuario, recurso, desde, hasta  | desde posterior a hasta                       |
 * | solicitante      | ADMINISTRADOR                               | resto de roles y sin usuario                  |
 * Valores límite de las fechas: el mismo día (incluido) y el día anterior y siguiente.
 */
class AuditoriaActividadesServiceImplTest {

    private static final Usuario ADMINISTRADOR = new Usuario("admin", Rol.ADMINISTRADOR);
    private static final LocalDateTime DIA_9 = LocalDateTime.of(2026, 12, 9, 10, 0);

    private ActividadesRepositorioMemoria repositorio;
    private RelojAjustable reloj;
    private AuditoriaActividadesServiceImpl servicio;

    //Reloj de prueba al que se le puede cambiar la hora
    private static final class RelojAjustable extends Clock {
        private Instant ahora;

        RelojAjustable(LocalDateTime fecha) {
            poner(fecha);
        }

        void poner(LocalDateTime fecha) {
            ahora = fecha.toInstant(ZoneOffset.UTC);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zona) {
            return this;
        }

        @Override
        public Instant instant() {
            return ahora;
        }
    }

    @BeforeEach
    void setUp() {
        repositorio = new ActividadesRepositorioMemoria();
        reloj = new RelojAjustable(DIA_9);
        servicio = new AuditoriaActividadesServiceImpl(repositorio, reloj);
    }

    //Registra una petición en la fecha indicada
    private void registrar(LocalDateTime fecha, String usuario, String metodo, String ruta, int codigo) {
        reloj.poner(fecha);
        servicio.registrar(usuario, "ROL", metodo, ruta, codigo);
    }

    private List<Long> ids(FiltroActividades filtro) throws SinPermisoException {
        return servicio.consultar(ADMINISTRADOR, filtro).stream().map(ActividadUsuario::id).toList();
    }

    // ---- Registrar ----

    @Test
    @DisplayName("Una modificación correcta se registra con todos sus datos y la fecha del servidor")
    void registrarModificacion() {
        // Ejecutar
        ActividadUsuario actividad = servicio.registrar(" lucia ", "PERSONAL_ADMINISTRATIVO", "PUT",
                "/pacientes/7", 200).orElseThrow();
        // Comprobar
        assertAll(
                () -> assertEquals(1, actividad.id()),
                () -> assertEquals("lucia", actividad.usuario()),
                () -> assertEquals("PERSONAL_ADMINISTRATIVO", actividad.rol()),
                () -> assertEquals(DIA_9, actividad.fechaHora()),
                () -> assertEquals(OperacionActividad.MODIFICACION, actividad.operacion()),
                () -> assertEquals("/pacientes", actividad.recurso()),
                () -> assertEquals(7L, actividad.recursoId()),
                () -> assertEquals(ResultadoActividad.CORRECTA, actividad.resultado()),
                () -> assertEquals(List.of(actividad), repositorio.todas()));
    }

    @Test
    @DisplayName("Un intento sin permiso (403) se registra como denegado")
    void registrarDenegada() {
        assertEquals(ResultadoActividad.DENEGADA,
                servicio.registrar("dr.lopez", "MEDICO", "DELETE", "/roles/5", 403).orElseThrow().resultado());
    }

    @ParameterizedTest(name = "{0} {1} -> {2}")
    @CsvSource({
        "GET,    /roles,    200",
        "POST,   /roles,    400",
        "PUT,    /roles/5,  404",
        "POST,   /citas,    409",
        "DELETE, /roles/5,  500"
    })
    @DisplayName("Las consultas y las peticiones con otros errores no se registran")
    void noSeRegistra(String metodo, String ruta, int codigo) {
        assertAll(
                () -> assertTrue(servicio.registrar("admin", "ADMINISTRADOR", metodo, ruta, codigo).isEmpty()),
                () -> assertTrue(repositorio.todas().isEmpty()));
    }

    @ParameterizedTest(name = "ruta \"{0}\"")
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    @DisplayName("Una petición sin ruta no se registra")
    void sinRuta(String ruta) {
        assertTrue(servicio.registrar("admin", "ADMINISTRADOR", "POST", ruta, 201).isEmpty());
    }

    @Test
    @DisplayName("Sin usuario ni rol se registra como desconocido")
    void usuarioDesconocido() {
        // Ejecutar
        ActividadUsuario actividad = servicio.registrar(null, " ", "POST", "/roles", 403).orElseThrow();
        // Comprobar
        assertAll(
                () -> assertEquals("desconocido", actividad.usuario()),
                () -> assertEquals("DESCONOCIDO", actividad.rol()));
    }

    @ParameterizedTest(name = "\"{0}\" -> recurso {1}, id {2}")
    @CsvSource({
        "/roles,                         /roles,                 ",
        "/roles/5,                       /roles,                5",
        "/citas/3/cancelar,              /citas/cancelar,       3",
        "/permisos/roles/5/historial,    /permisos/roles/historial, 5",
        "/roles/0,                       /roles,                ",
        "/roles/99999999999999999999,    /roles,                ",
        "/roles/abc,                     /roles/abc,            ",
        "/,                              /,                     "
    })
    @DisplayName("El recurso es la ruta sin los números y el id, el primer número positivo (conjetura de errores)")
    void recursoEId(String ruta, String recurso, Long id) {
        assertAll(
                () -> assertEquals(recurso, AuditoriaActividadesServiceImpl.recurso(ruta)),
                () -> assertEquals(id, AuditoriaActividadesServiceImpl.recursoId(ruta)));
    }

    // ---- Consultar ----

    @Test
    @DisplayName("Sin filtros devuelve todas, de la más reciente a la más antigua y, a igual fecha, por id")
    void consultarTodas() throws SinPermisoException {
        // Preparar
        registrar(DIA_9.minusDays(1), "lucia", "POST", "/pacientes", 201);
        registrar(DIA_9, "admin", "PUT", "/roles/5", 200);
        registrar(DIA_9, "admin", "DELETE", "/roles/5", 204);
        // Ejecutar y comprobar
        assertAll(
                () -> assertEquals(List.of(3L, 2L, 1L), ids(FiltroActividades.sinFiltros())),
                () -> assertEquals(List.of(3L, 2L, 1L), ids(null)));
    }

    @Test
    @DisplayName("Los filtros por usuario (sin distinguir mayúsculas) y por recurso se aplican y se combinan")
    void filtrosUsuarioYRecurso() throws SinPermisoException {
        // Preparar
        registrar(DIA_9, "lucia", "POST", "/pacientes", 201);
        registrar(DIA_9, "admin", "POST", "/pacientes", 201);
        registrar(DIA_9, "admin", "POST", "/roles", 201);
        // Ejecutar y comprobar
        assertAll(
                () -> assertEquals(List.of(3L, 2L), ids(new FiltroActividades(" ADMIN ", null, null, null))),
                () -> assertEquals(List.of(2L, 1L), ids(new FiltroActividades(null, "/pacientes", null, null))),
                () -> assertEquals(List.of(2L), ids(new FiltroActividades("admin", "/pacientes", null, null))),
                () -> assertEquals(List.of(3L, 2L, 1L), ids(new FiltroActividades(" ", " ", null, null))),
                () -> assertTrue(ids(new FiltroActividades("nadie", null, null, null)).isEmpty()));
    }

    @ParameterizedTest(name = "desde {0} hasta {1}")
    @CsvSource({
        "2026-12-09, 2026-12-09, '2'",
        "2026-12-08, 2026-12-10, '3,2,1'",
        "2026-12-10, ,           '3'",
        ",           2026-12-08, '1'",
        "2026-12-11, ,           ''"
    })
    @DisplayName("El filtro por fechas incluye los dos extremos (valores límite)")
    void filtroFechas(LocalDate desde, LocalDate hasta, String esperados) throws SinPermisoException {
        // Preparar
        registrar(DIA_9.minusDays(1), "lucia", "POST", "/pacientes", 201);
        registrar(DIA_9, "lucia", "POST", "/pacientes", 201);
        registrar(DIA_9.plusDays(1).withHour(23).withMinute(59), "lucia", "POST", "/pacientes", 201);
        List<Long> esperadosIds = esperados.isBlank() ? List.of()
                : java.util.Arrays.stream(esperados.split(",")).map(Long::valueOf).toList();
        // Ejecutar y comprobar
        assertEquals(esperadosIds, ids(new FiltroActividades(null, null, desde, hasta)));
    }

    @Test
    @DisplayName("Desde posterior a hasta se rechaza")
    void desdePosterior() {
        // Ejecutar
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> servicio.consultar(
                ADMINISTRADOR, new FiltroActividades(null, null, LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 9))));
        // Comprobar
        assertEquals("La fecha desde no puede ser posterior a la fecha hasta", e.getMessage());
    }

    // ---- Permisos y construcción ----

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = "ADMINISTRADOR", mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("Un usuario que no es administrador no puede consultar el registro")
    void sinPermiso(Rol rol) {
        assertThrows(SinPermisoException.class, () -> servicio.consultar(new Usuario("otro", rol), null));
    }

    @Test
    @DisplayName("Sin usuario tampoco se puede consultar")
    void sinUsuario() {
        assertThrows(SinPermisoException.class, () -> servicio.consultar(null, null));
    }

    @Test
    @DisplayName("El servicio exige el repositorio y el reloj; el constructor público usa el reloj del sistema")
    void construccion() {
        assertAll(
                () -> assertThrows(IllegalArgumentException.class, () -> new AuditoriaActividadesServiceImpl(null)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> new AuditoriaActividadesServiceImpl(repositorio, null)),
                () -> assertTrue(new AuditoriaActividadesServiceImpl(repositorio)
                        .registrar("a", "R", "POST", "/x", 201).isPresent()),
                () -> assertNull(OperacionActividad.desdeMetodo("GET")));
    }
}
