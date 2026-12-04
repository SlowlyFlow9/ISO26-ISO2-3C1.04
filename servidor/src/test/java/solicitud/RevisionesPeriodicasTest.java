package solicitud;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import cita.Cita;
import cita.CitasRepositorioMemoria;
import cita.EstadoCita;
import cita.IdentidadPacienteMemoria;
import cita.ServiciosCitasPrueba;
import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

/**
 * CU10: Pruebas del cálculo de las revisiones periódicas (D-060).
 */
class RevisionesPeriodicasTest {

    private static final Usuario PACIENTE = new Usuario("paciente1", Rol.PACIENTE);
    private static final LocalDateTime FECHA_CITA = LocalDateTime.of(2026, 12, 10, 9, 30);

    private SolicitudesRepositorioMemoria solicitudes;
    private CitasRepositorioMemoria citas;
    private SeguimientosServiceImpl servicio;

    @BeforeEach
    void preparar() {

        solicitudes = new SolicitudesRepositorioMemoria();
        citas = new CitasRepositorioMemoria();
        IdentidadPacienteMemoria identidad = new IdentidadPacienteMemoria();
        identidad.vincular("paciente1", 10L);

        servicio = new SeguimientosServiceImpl(solicitudes, identidad,
                ServiciosCitasPrueba.citas(citas, identidad));
    }

    private SolicitudPrueba seguimiento(int intervalo, UnidadPeriodicidad unidad,
            int repeticiones, EstadoSolicitud estado) {

        return solicitudes.guardar(new SolicitudPrueba(0, 10L, 20L, 30L, "Control", "Revision",
                Prioridad.ORDINARIA, LocalDateTime.of(2026, 11, 1, 9, 0), estado,
                intervalo, unidad, repeticiones, null));
    }

    private Cita cita(long pacienteId, Long solicitudId, EstadoCita estado, LocalDateTime fecha) {

        Cita cita = new Cita();
        cita.setPacienteId(pacienteId);
        cita.setTipoPruebaId(30L);
        cita.setFechaHora(fecha);
        cita.setEstado(estado);
        cita.setSolicitudId(solicitudId);

        return citas.guardar(cita);
    }

    @Test
    void conCitaLaPrimeraEsLaCitaYLasSiguientesSonPrevistas() throws Exception {

        SolicitudPrueba s = seguimiento(3, UnidadPeriodicidad.MESES, 3, EstadoSolicitud.CITADA);
        Cita c = cita(10L, s.getId(), EstadoCita.CONFIRMADA, FECHA_CITA);

        List<RevisionPeriodica> revisiones = servicio.listarMisRevisiones(PACIENTE);

        assertEquals(List.of(
                new RevisionPeriodica(s.getId(), 30L, 1, 3, FECHA_CITA, c.getId(),
                        RevisionPeriodica.Estado.CITADA),
                new RevisionPeriodica(s.getId(), 30L, 2, 3, FECHA_CITA.plusMonths(3), null,
                        RevisionPeriodica.Estado.PREVISTA),
                new RevisionPeriodica(s.getId(), 30L, 3, 3, FECHA_CITA.plusMonths(6), null,
                        RevisionPeriodica.Estado.PREVISTA)),
                revisiones);
    }

    @Test
    void citaRealizada() throws Exception {

        SolicitudPrueba s = seguimiento(2, UnidadPeriodicidad.SEMANAS, 2, EstadoSolicitud.REALIZADA);
        cita(10L, s.getId(), EstadoCita.REALIZADA, FECHA_CITA);

        List<RevisionPeriodica> revisiones = servicio.listarMisRevisiones(PACIENTE);

        assertEquals(RevisionPeriodica.Estado.REALIZADA, revisiones.get(0).estado());
        assertEquals(FECHA_CITA.plusWeeks(2), revisiones.get(1).fechaPrevista());
    }

    @Test
    void sinCitaNoHayFechas() throws Exception {

        seguimiento(10, UnidadPeriodicidad.DIAS, 2, EstadoSolicitud.PENDIENTE_CITACION);

        List<RevisionPeriodica> revisiones = servicio.listarMisRevisiones(PACIENTE);

        assertEquals(RevisionPeriodica.Estado.PENDIENTE_CITA, revisiones.get(0).estado());
        assertEquals(RevisionPeriodica.Estado.PREVISTA, revisiones.get(1).estado());
        assertTrue(revisiones.stream().allMatch(r -> r.fechaPrevista() == null && r.citaId() == null));
    }

    @Test
    void laCitaCanceladaNoCuentaYLaDiariaSumaDias() throws Exception {

        SolicitudPrueba s = seguimiento(10, UnidadPeriodicidad.DIAS, 2, EstadoSolicitud.CITADA);
        cita(10L, s.getId(), EstadoCita.CANCELADA, FECHA_CITA.minusDays(5));
        Cita buena = cita(10L, s.getId(), EstadoCita.PROGRAMADA, FECHA_CITA);

        List<RevisionPeriodica> revisiones = servicio.listarMisRevisiones(PACIENTE);

        assertEquals(buena.getId(), revisiones.get(0).citaId());
        assertEquals(FECHA_CITA.plusDays(10), revisiones.get(1).fechaPrevista());
    }

    @Test
    void ignoraCitasSinSolicitudYAnulados() throws Exception {

        seguimiento(1, UnidadPeriodicidad.MESES, 2, EstadoSolicitud.ANULADA);
        cita(10L, null, EstadoCita.PROGRAMADA, FECHA_CITA);

        assertTrue(servicio.listarMisRevisiones(PACIENTE).isEmpty());
    }

    @Test
    void soloPacientes() {

        for (Rol rol : Arrays.stream(Rol.values()).filter(r -> r != Rol.PACIENTE).toList()) {
            assertThrows(SinPermisoException.class,
                    () -> servicio.listarMisRevisiones(new Usuario("paciente1", rol)));
        }
    }
}
