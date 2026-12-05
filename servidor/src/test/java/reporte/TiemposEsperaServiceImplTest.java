package reporte;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import cita.Cita;
import cita.CitasRepositorioMemoria;
import cita.EstadoCita;
import paciente.DatosInvalidosException;
import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;
import solicitud.EstadoSolicitud;
import solicitud.Prioridad;
import solicitud.SolicitudPrueba;
import solicitud.SolicitudesRepositorioMemoria;

class TiemposEsperaServiceImplTest {

    private static final LocalDate DESDE =
            LocalDate.of(2026, 12, 1);
    private static final LocalDate HASTA =
            LocalDate.of(2026, 12, 3);

    private final Usuario administrativo =
            new Usuario("administrativo",
                    Rol.PERSONAL_ADMINISTRATIVO);
    private final Usuario medico =
            new Usuario("medico", Rol.MEDICO);

    private SolicitudesRepositorioMemoria solicitudes;
    private CitasRepositorioMemoria citas;
    private TiemposEsperaService servicio;

    @BeforeEach
    void preparar() {
        solicitudes = new SolicitudesRepositorioMemoria();
        citas = new CitasRepositorioMemoria();
        servicio = new TiemposEsperaServiceImpl(solicitudes, citas);
    }

    @Test
    void agrupaPorTipoYPrioridadCalculaMediasYRespetaElPeriodo()
            throws Exception {
        SolicitudPrueba primera = guardarSolicitud(
                1, 7, Prioridad.URGENTE,
                LocalDateTime.of(2026, 12, 1, 8, 0),
                EstadoSolicitud.CITADA);
        crearCita(primera, LocalDateTime.of(2026, 12, 2, 8, 0),
                EstadoCita.PROGRAMADA);

        SolicitudPrueba segunda = guardarSolicitud(
                2, 7, Prioridad.URGENTE,
                LocalDateTime.of(2026, 12, 2, 0, 0),
                EstadoSolicitud.REALIZADA);
        crearCita(segunda, LocalDateTime.of(2026, 12, 3, 12, 0),
                EstadoCita.REALIZADA);

        guardarSolicitud(
                3, 7, Prioridad.URGENTE,
                LocalDateTime.of(2026, 12, 3, 12, 0),
                EstadoSolicitud.PENDIENTE_CITACION);
        guardarSolicitud(
                4, 7, Prioridad.URGENTE,
                LocalDateTime.of(2026, 12, 2, 8, 0),
                EstadoSolicitud.ANULADA);

        SolicitudPrueba fueraDelPeriodo = guardarSolicitud(
                5, 7, Prioridad.URGENTE,
                LocalDateTime.of(2026, 11, 30, 23, 59),
                EstadoSolicitud.CITADA);
        crearCita(fueraDelPeriodo,
                LocalDateTime.of(2026, 12, 1, 8, 0),
                EstadoCita.PROGRAMADA);

        guardarSolicitud(
                6, 8, Prioridad.ORDINARIA,
                LocalDateTime.of(2026, 12, 2, 8, 0),
                EstadoSolicitud.PENDIENTE_CITACION);

        InformeTiemposEspera informe = servicio.generar(
                administrativo, DESDE, HASTA, 7L,
                Prioridad.URGENTE);

        assertEquals("2026-12-01", informe.desde());
        assertEquals("2026-12-03", informe.hasta());
        assertEquals(1, informe.grupos().size());

        var grupo = informe.grupos().get(0);
        assertEquals(7, grupo.tipoPruebaId());
        assertEquals(Prioridad.URGENTE, grupo.prioridad());
        assertEquals(2, grupo.solicitudesConCita());
        assertEquals(1.25, grupo.mediaDiasConCita(), 0.001);
        assertEquals(1, grupo.solicitudesPendientes());
        assertEquals(0.5, grupo.mediaDiasPendientes(), 0.001);
    }

    @Test
    void unaCitaPosteriorAlCierreDelPeriodoSeConsideraPendiente()
            throws Exception {
        SolicitudPrueba solicitud = guardarSolicitud(
                1, 7, Prioridad.PREFERENTE,
                LocalDateTime.of(2026, 12, 3, 12, 0),
                EstadoSolicitud.CITADA);
        crearCita(solicitud,
                LocalDateTime.of(2026, 12, 4, 8, 0),
                EstadoCita.PROGRAMADA);

        var grupo = servicio.generar(
                administrativo, DESDE, HASTA, null, null)
                .grupos().get(0);

        assertEquals(0, grupo.solicitudesConCita());
        assertEquals(1, grupo.solicitudesPendientes());
        assertEquals(0.5, grupo.mediaDiasPendientes(), 0.001);
    }

    @Test
    void filtraCitasCanceladasYOrdenaLosGrupos()
            throws Exception {
        SolicitudPrueba ordinaria = guardarSolicitud(
                1, 9, Prioridad.ORDINARIA,
                LocalDateTime.of(2026, 12, 1, 8, 0),
                EstadoSolicitud.PENDIENTE_CITACION);
        crearCita(ordinaria, LocalDateTime.of(2026, 12, 2, 8, 0),
                EstadoCita.CANCELADA);

        guardarSolicitud(
                2, 8, Prioridad.URGENTE,
                LocalDateTime.of(2026, 12, 1, 8, 0),
                EstadoSolicitud.PENDIENTE_CITACION);
        guardarSolicitud(
                3, 7, Prioridad.PREFERENTE,
                LocalDateTime.of(2026, 12, 1, 8, 0),
                EstadoSolicitud.PENDIENTE_CITACION);

        var grupos = servicio.generar(
                administrativo, DESDE, HASTA, null, null)
                .grupos();

        assertEquals(3, grupos.size());
        assertEquals(7, grupos.get(0).tipoPruebaId());
        assertEquals(8, grupos.get(1).tipoPruebaId());
        assertEquals(9, grupos.get(2).tipoPruebaId());
        assertEquals(1, grupos.get(2).solicitudesPendientes());
    }

    @Test
    void devuelveVacioSiNoHaySolicitudes()
            throws Exception {
        assertTrue(servicio.generar(
                administrativo, DESDE, HASTA, null, null)
                .grupos().isEmpty());
    }

    @Test
    void exigeRolAdministrativo() {
        assertThrows(SinPermisoException.class,
                () -> servicio.generar(
                        medico, DESDE, HASTA, null, null));
        assertThrows(SinPermisoException.class,
                () -> servicio.generar(
                        null, DESDE, HASTA, null, null));
    }

    @Test
    void rechazaFechasYFiltrosInvalidos() {
        assertThrows(DatosInvalidosException.class,
                () -> servicio.generar(
                        administrativo, null, HASTA, null, null));
        assertThrows(DatosInvalidosException.class,
                () -> servicio.generar(
                        administrativo, DESDE, null, null, null));
        assertThrows(DatosInvalidosException.class,
                () -> servicio.generar(
                        administrativo, HASTA, DESDE, null, null));
        assertThrows(DatosInvalidosException.class,
                () -> servicio.generar(
                        administrativo, DESDE, HASTA, 0L, null));
    }

    private SolicitudPrueba guardarSolicitud(
            long id,
            long tipoPruebaId,
            Prioridad prioridad,
            LocalDateTime fecha,
            EstadoSolicitud estado) {
        return solicitudes.guardar(new SolicitudPrueba(
                id, 100, 200, tipoPruebaId,
                "indicacion", "justificacion",
                prioridad, fecha, estado));
    }

    private void crearCita(
            SolicitudPrueba solicitud,
            LocalDateTime fecha,
            EstadoCita estado) {
        Cita cita = new Cita();
        cita.setSolicitudId(solicitud.getId());
        cita.setFechaHora(fecha);
        cita.setEstado(estado);
        citas.guardar(cita);
    }
}
