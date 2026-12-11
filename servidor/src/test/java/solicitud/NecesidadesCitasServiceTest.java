package solicitud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import cita.Cita;
import cita.CitasRepositorioMemoria;
import cita.EstadoCita;

class NecesidadesCitasServiceTest {

    private SolicitudesRepositorioMemoria solicitudes;
    private CitasRepositorioMemoria citas;
    private NecesidadesCitasServiceImpl servicio;

    @BeforeEach
    void preparar() {
        solicitudes = new SolicitudesRepositorioMemoria();
        citas = new CitasRepositorioMemoria();
        servicio = new NecesidadesCitasServiceImpl(solicitudes, citas);
    }

    private SolicitudPrueba seguimiento(
            EstadoSolicitud estado,
            int intervalo,
            UnidadPeriodicidad unidad,
            int repeticiones) {

        return solicitudes.guardar(new SolicitudPrueba(
                0, 10L, 20L, 30L,
                "Control periodico", "Revision",
                Prioridad.ORDINARIA,
                LocalDateTime.of(2026, 10, 1, 9, 0),
                estado,
                intervalo, unidad, repeticiones, null));
    }

    private Cita cita(long solicitudId, LocalDateTime fecha, EstadoCita estado) {
        Cita cita = new Cita();
        cita.setPacienteId(10L);
        cita.setMedicoId(20L);
        cita.setTipoPruebaId(30L);
        cita.setSolicitudId(solicitudId);
        cita.setFechaHora(fecha);
        cita.setEstado(estado);
        return citas.guardar(cita);
    }

    @Test
    void generaUnaSolicitudPendienteCuandoLlegaLaPrimeraRevision() {
        SolicitudPrueba seguimiento = seguimiento(
                EstadoSolicitud.REALIZADA,
                1,
                UnidadPeriodicidad.MESES,
                3);
        cita(seguimiento.getId(),
                LocalDateTime.of(2026, 10, 10, 9, 0),
                EstadoCita.REALIZADA);

        List<NecesidadCitaPeriodica> necesidades =
                servicio.generarNecesidadesCitas(
                        LocalDateTime.of(2026, 11, 10, 9, 0));

        assertEquals(1, necesidades.size());
        assertEquals(seguimiento.getId(), necesidades.get(0).solicitudOrigenId());

        SolicitudPrueba generada = solicitudes.buscarPorId(
                necesidades.get(0).solicitudGeneradaId()).orElseThrow();
        assertEquals(EstadoSolicitud.PENDIENTE_CITACION, generada.getEstado());
        assertEquals(seguimiento.getId(), generada.getSolicitudOrigenId());
        assertTrue(generada.getIntervalo() == null);
    }

    @Test
    void noGeneraAntesDeLaFechaNecesaria() {
        SolicitudPrueba seguimiento = seguimiento(
                EstadoSolicitud.CITADA,
                2,
                UnidadPeriodicidad.SEMANAS,
                3);
        cita(seguimiento.getId(),
                LocalDateTime.of(2026, 12, 1, 9, 0),
                EstadoCita.CONFIRMADA);

        assertTrue(servicio.generarNecesidadesCitas(
                LocalDateTime.of(2026, 12, 5, 9, 0)).isEmpty());
    }

    @Test
    void noDuplicaLaNecesidadPendiente() {
        SolicitudPrueba seguimiento = seguimiento(
                EstadoSolicitud.REALIZADA,
                1,
                UnidadPeriodicidad.MESES,
                3);
        cita(seguimiento.getId(),
                LocalDateTime.of(2026, 10, 10, 9, 0),
                EstadoCita.REALIZADA);

        LocalDateTime ahora = LocalDateTime.of(2026, 12, 10, 9, 0);
        assertEquals(1, servicio.generarNecesidadesCitas(ahora).size());
        assertTrue(servicio.generarNecesidadesCitas(ahora).isEmpty());
    }

    @Test
    void noRecreaUnaNecesidadAnulada() {
        SolicitudPrueba seguimiento = seguimiento(
                EstadoSolicitud.REALIZADA,
                1,
                UnidadPeriodicidad.MESES,
                3);
        cita(seguimiento.getId(),
                LocalDateTime.of(2026, 10, 10, 9, 0),
                EstadoCita.REALIZADA);

        LocalDateTime ahora = LocalDateTime.of(2026, 11, 15, 9, 0);
        List<NecesidadCitaPeriodica> necesidades =
                servicio.generarNecesidadesCitas(ahora);
        assertEquals(1, necesidades.size());

        SolicitudPrueba generada = solicitudes.buscarPorId(
                necesidades.get(0).solicitudGeneradaId()).orElseThrow();
        solicitudes.guardar(generada.conEstado(EstadoSolicitud.ANULADA));

        assertTrue(servicio.generarNecesidadesCitas(ahora).isEmpty());

        // La serie sigue en la fecha posterior a la repeticion anulada.
        List<NecesidadCitaPeriodica> siguientes =
                servicio.generarNecesidadesCitas(ahora.plusYears(1));
        assertEquals(1, siguientes.size());
        assertEquals(LocalDateTime.of(2026, 12, 10, 9, 0),
                siguientes.get(0).fechaNecesidad());
    }

    @Test
    void noGeneraSinCitaInicialNiParaSeguimientosAnulados() {
        SolicitudPrueba pendiente = seguimiento(
                EstadoSolicitud.PENDIENTE_CITACION,
                1,
                UnidadPeriodicidad.MESES,
                2);
        SolicitudPrueba anulada = seguimiento(
                EstadoSolicitud.ANULADA,
                1,
                UnidadPeriodicidad.MESES,
                2);
        cita(anulada.getId(),
                LocalDateTime.of(2026, 10, 10, 9, 0),
                EstadoCita.REALIZADA);

        assertTrue(servicio.generarNecesidadesCitas(
                LocalDateTime.of(2026, 12, 10, 9, 0)).isEmpty());
        assertTrue(pendiente.esSeguimiento());
    }

    @Test
    void unaCitaCanceladaNoAbreLaSiguienteNecesidad() {
        SolicitudPrueba seguimiento = seguimiento(
                EstadoSolicitud.REALIZADA,
                1,
                UnidadPeriodicidad.MESES,
                2);
        cita(seguimiento.getId(),
                LocalDateTime.of(2026, 10, 10, 9, 0),
                EstadoCita.CANCELADA);

        assertTrue(servicio.generarNecesidadesCitas(
                LocalDateTime.of(2026, 12, 10, 9, 0)).isEmpty());
    }
}
