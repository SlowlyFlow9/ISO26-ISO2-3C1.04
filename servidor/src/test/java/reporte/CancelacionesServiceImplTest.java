package reporte;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import cita.Cita;
import cita.CitasRepositorioMemoria;
import cita.EstadoCita;
import paciente.DatosInvalidosException;
import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

class CancelacionesServiceImplTest {

    private CitasRepositorioMemoria repositorio;
    private CancelacionesServiceImpl servicio;
    private Usuario administrativo;

    private final LocalDate desde =
            LocalDate.of(2026, 12, 1);

    private final LocalDate hasta =
            LocalDate.of(2026, 12, 10);

    @BeforeEach
    void preparar() {

        repositorio = new CitasRepositorioMemoria();
        servicio = new CancelacionesServiceImpl(repositorio);

        administrativo = new Usuario(
                "administrativo",
                Rol.PERSONAL_ADMINISTRATIVO);
    }

    private Cita guardarCita(
            EstadoCita estado,
            LocalDateTime fecha) {

        Cita cita = new Cita();

        cita.setPacienteId(1L);
        cita.setMedicoId(1L);
        cita.setTipoPruebaId(1L);
        cita.setEstado(estado);
        cita.setFechaHora(fecha);

        return repositorio.guardar(cita);
    }

    @Test
    void generaInformeDeCancelaciones() throws Exception {

        guardarCita(EstadoCita.CANCELADA,
                desde.atTime(10, 0));

        guardarCita(EstadoCita.CANCELADA,
                desde.plusDays(2).atTime(12, 0));

        InformeCancelaciones informe =
                servicio.generar(
                        administrativo, desde, hasta);

        assertEquals(2L, informe.totalCancelaciones());
        assertEquals(2, informe.detalle().size());
        assertEquals(desde.toString(), informe.desde());
        assertEquals(hasta.toString(), informe.hasta());
    }

    @Test
    void agrupaCancelacionesDelMismoDia() throws Exception {

        guardarCita(EstadoCita.CANCELADA,
                desde.atTime(9, 0));

        guardarCita(EstadoCita.CANCELADA,
                desde.atTime(15, 0));

        InformeCancelaciones informe =
                servicio.generar(
                        administrativo, desde, hasta);

        assertEquals(2L, informe.totalCancelaciones());
        assertEquals(1, informe.detalle().size());

        assertEquals(2L,
                informe.detalle().get(0).cancelaciones());
    }

    @Test
    void excluyeCitasProgramadas() throws Exception {

        guardarCita(EstadoCita.PROGRAMADA,
                desde.atTime(10, 0));

        assertEquals(0L,
                servicio.generar(administrativo,
                        desde, hasta).totalCancelaciones());
    }

    @Test
    void excluyeCitasConfirmadas() throws Exception {

        guardarCita(EstadoCita.CONFIRMADA,
                desde.atTime(10, 0));

        assertEquals(0L,
                servicio.generar(administrativo,
                        desde, hasta).totalCancelaciones());
    }

    @Test
    void excluyeCitasRealizadas() throws Exception {

        guardarCita(EstadoCita.REALIZADA,
                desde.atTime(10, 0));

        assertEquals(0L,
                servicio.generar(administrativo,
                        desde, hasta).totalCancelaciones());
    }

    @Test
    void incluyeFechaInicial() throws Exception {

        guardarCita(EstadoCita.CANCELADA,
                desde.atStartOfDay());

        assertEquals(1L,
                servicio.generar(administrativo,
                        desde, hasta).totalCancelaciones());
    }

    @Test
    void incluyeFechaFinal() throws Exception {

        guardarCita(EstadoCita.CANCELADA,
                hasta.atTime(23, 59, 59));

        assertEquals(1L,
                servicio.generar(administrativo,
                        desde, hasta).totalCancelaciones());
    }

    @Test
    void excluyeCitasAnterioresAlPeriodo() throws Exception {

        guardarCita(EstadoCita.CANCELADA,
                desde.minusDays(1).atTime(10, 0));

        assertEquals(0L,
                servicio.generar(administrativo,
                        desde, hasta).totalCancelaciones());
    }

    @Test
    void excluyeCitasPosterioresAlPeriodo() throws Exception {

        guardarCita(EstadoCita.CANCELADA,
                hasta.plusDays(1).atTime(10, 0));

        assertEquals(0L,
                servicio.generar(administrativo,
                        desde, hasta).totalCancelaciones());
    }

    @Test
    void permiteConsultarUnSoloDia() throws Exception {

        guardarCita(EstadoCita.CANCELADA,
                desde.atTime(12, 0));

        assertEquals(1L,
                servicio.generar(administrativo,
                        desde, desde).totalCancelaciones());
    }

    @Test
    void devuelveInformeVacioSinCancelaciones()
            throws Exception {

        InformeCancelaciones informe =
                servicio.generar(
                        administrativo, desde, hasta);

        assertEquals(0L, informe.totalCancelaciones());
        assertTrue(informe.detalle().isEmpty());
    }

    @Test
    void rechazaFechaInicialNula() {

        assertThrows(DatosInvalidosException.class,
                () -> servicio.generar(
                        administrativo, null, hasta));
    }

    @Test
    void rechazaFechaFinalNula() {

        assertThrows(DatosInvalidosException.class,
                () -> servicio.generar(
                        administrativo, desde, null));
    }

    @Test
    void rechazaIntervaloIncorrecto() {

        assertThrows(DatosInvalidosException.class,
                () -> servicio.generar(
                        administrativo, hasta, desde));
    }

    @Test
    void rechazaPacienteSinPermiso() {

        Usuario paciente = new Usuario(
                "paciente", Rol.PACIENTE);

        assertThrows(SinPermisoException.class,
                () -> servicio.generar(
                        paciente, desde, hasta));
    }

    @Test
    void rechazaUsuarioNulo() {

        assertThrows(SinPermisoException.class,
                () -> servicio.generar(
                        null, desde, hasta));
    }

    @Test
    void ignoraCitasSinFecha() throws Exception {

        guardarCita(EstadoCita.CANCELADA, null);

        assertEquals(0L,
                servicio.generar(administrativo,
                        desde, hasta).totalCancelaciones());
    }

    @Test
    void ordenaResultadosPorFecha() throws Exception {

        guardarCita(EstadoCita.CANCELADA,
                hasta.atTime(10, 0));

        guardarCita(EstadoCita.CANCELADA,
                desde.atTime(10, 0));

        InformeCancelaciones informe =
                servicio.generar(
                        administrativo, desde, hasta);

        assertEquals(desde.toString(),
                informe.detalle().get(0).fecha());

        assertEquals(hasta.toString(),
                informe.detalle().get(1).fecha());
    }

    @Test
    void generarInformeNoModificaLasCitas()
            throws Exception {

        Cita cita = guardarCita(
                EstadoCita.CANCELADA,
                desde.atTime(10, 0));

        servicio.generar(administrativo, desde, hasta);

        Cita guardada = repositorio.buscarPorId(
                cita.getId()).orElseThrow();

        assertEquals(EstadoCita.CANCELADA,
                guardada.getEstado());

        assertEquals(desde.atTime(10, 0),
                guardada.getFechaHora());

        assertEquals(1, repositorio.todas().size());
    }

    @Test
    void detalleDelInformeEsInmutable() {

        List<InformeCancelaciones.CancelacionesDia> detalle =
                new ArrayList<>();

        detalle.add(
                new InformeCancelaciones.CancelacionesDia(
                        desde.toString(), 1L));

        InformeCancelaciones informe =
                new InformeCancelaciones(
                        desde.toString(),
                        hasta.toString(),
                        1L,
                        detalle);

        detalle.clear();

        assertEquals(1, informe.detalle().size());

        assertThrows(UnsupportedOperationException.class,
                () -> informe.detalle().clear());
    }
}