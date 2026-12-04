package reporte;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import informe.InformePrueba;
import informe.InformesRepositorioMemoria;

import paciente.DatosInvalidosException;
import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

import solicitud.EstadoSolicitud;
import solicitud.Prioridad;
import solicitud.SolicitudPrueba;
import solicitud.SolicitudesRepositorioMemoria;

class ReportesUsoServiceImplTest {

    private SolicitudesRepositorioMemoria solicitudes;
    private InformesRepositorioMemoria informes;

    private ReportesUsoService servicio;

    private final Usuario admin =
            new Usuario("admin", Rol.ADMINISTRADOR);

    private final Usuario medico =
            new Usuario("medico", Rol.MEDICO);

    private final LocalDate desde =
            LocalDate.of(2026, 12, 1);

    private final LocalDate hasta =
            LocalDate.of(2026, 12, 3);

    @BeforeEach
    void preparar() {

        solicitudes = new SolicitudesRepositorioMemoria();

        informes = new InformesRepositorioMemoria();

        servicio = new ReportesUsoServiceImpl(
                solicitudes, informes);
    }

    private SolicitudPrueba crearSolicitud(
            LocalDateTime fecha) {

        return solicitudes.guardar(new SolicitudPrueba(
                0,
                1,
                1,
                1,
                "Indicación",
                "Justificación",
                Prioridad.ORDINARIA,
                fecha,
                EstadoSolicitud.PENDIENTE_CITACION));
    }

    private SolicitudPrueba crearAnulada(
            LocalDateTime fechaSolicitud,
            LocalDateTime fechaAnulacion) {

        return solicitudes.guardar(new SolicitudPrueba(
                0,
                1,
                1,
                1,
                "Indicación",
                "Justificación",
                Prioridad.ORDINARIA,
                fechaSolicitud,
                EstadoSolicitud.ANULADA,
                null,
                null,
                null,
                null,
                "Anulación de prueba",
                fechaAnulacion));
    }

    private void crearInforme(
            SolicitudPrueba solicitud,
            LocalDateTime fecha) {

        solicitudes.guardar(
                solicitud.conEstado(EstadoSolicitud.REALIZADA));

        informes.guardar(new InformePrueba(
                0,
                solicitud.getId(),
                solicitud.getPacienteId(),
                solicitud.getTipoPruebaId(),
                "Hallazgos",
                "Conclusión",
                "",
                "medico",
                fecha));
    }

    @Test
    void generaReporteSinActividad()
            throws Exception {

        ReporteUso reporte = servicio.generar(
                admin, desde, hasta);

        assertEquals(0, reporte.solicitudes());
        assertEquals(0, reporte.anulaciones());
        assertEquals(0, reporte.informes());

        assertTrue(reporte.detalle().isEmpty());

        assertEquals("2026-12-01", reporte.desde());
        assertEquals("2026-12-03", reporte.hasta());
    }

    @Test
    void cuentaSolicitudesDelPeriodo()
            throws Exception {

        crearSolicitud(desde.atTime(8, 0));
        crearSolicitud(desde.atTime(10, 0));
        crearSolicitud(hasta.atTime(12, 0));

        ReporteUso reporte = servicio.generar(
                admin, desde, hasta);

        assertEquals(3, reporte.solicitudes());

        assertEquals(2, reporte.detalle().size());

        assertEquals(2,
                reporte.detalle().get(0).solicitudes());

        assertEquals(1,
                reporte.detalle().get(1).solicitudes());
    }

    @Test
    void excluyeSolicitudesFueraDelPeriodo()
            throws Exception {

        crearSolicitud(desde.minusDays(1).atTime(10, 0));

        crearSolicitud(hasta.plusDays(1).atTime(10, 0));

        crearSolicitud(desde.atTime(10, 0));

        ReporteUso reporte = servicio.generar(
                admin, desde, hasta);

        assertEquals(1, reporte.solicitudes());
    }

    @Test
    void incluyeLosLimitesDelPeriodo()
            throws Exception {

        crearSolicitud(desde.atStartOfDay());

        crearSolicitud(hasta.atTime(23, 59, 59));

        ReporteUso reporte = servicio.generar(
                admin, desde, hasta);

        assertEquals(2, reporte.solicitudes());
    }

    @Test
    void contabilizaAnulaciones()
            throws Exception {

        crearAnulada(
                desde.atTime(8, 0),
                hasta.atTime(12, 0));

        ReporteUso reporte = servicio.generar(
                admin, desde, hasta);

        assertEquals(1, reporte.solicitudes());
        assertEquals(1, reporte.anulaciones());

        assertEquals(1,
                reporte.detalle().get(1).anulaciones());
    }

    @Test
    void contabilizaAnulacionDeSolicitudAnterior()
            throws Exception {

        crearAnulada(
                desde.minusDays(5).atTime(8, 0),
                desde.atTime(12, 0));

        ReporteUso reporte = servicio.generar(
                admin, desde, hasta);

        assertEquals(0, reporte.solicitudes());
        assertEquals(1, reporte.anulaciones());
    }

    @Test
    void excluyeAnulacionFueraDelPeriodo()
            throws Exception {

        crearAnulada(
                desde.atTime(8, 0),
                hasta.plusDays(1).atTime(12, 0));

        ReporteUso reporte = servicio.generar(
                admin, desde, hasta);

        assertEquals(1, reporte.solicitudes());
        assertEquals(0, reporte.anulaciones());
    }

    @Test
    void contabilizaInformes()
            throws Exception {

        SolicitudPrueba solicitud = crearSolicitud(
                desde.atTime(8, 0));

        crearInforme(solicitud, hasta.atTime(10, 0));

        ReporteUso reporte = servicio.generar(
                admin, desde, hasta);

        assertEquals(1, reporte.solicitudes());
        assertEquals(1, reporte.informes());
    }

    @Test
    void contabilizaInformeDeSolicitudAnterior()
            throws Exception {

        SolicitudPrueba solicitud = crearSolicitud(
                desde.minusDays(5).atTime(8, 0));

        crearInforme(solicitud, desde.atTime(10, 0));

        ReporteUso reporte = servicio.generar(
                admin, desde, hasta);

        assertEquals(0, reporte.solicitudes());
        assertEquals(1, reporte.informes());
    }

    @Test
    void excluyeInformesFueraDelPeriodo()
            throws Exception {

        SolicitudPrueba solicitud = crearSolicitud(
                desde.atTime(8, 0));

        crearInforme(
                solicitud,
                hasta.plusDays(1).atTime(10, 0));

        ReporteUso reporte = servicio.generar(
                admin, desde, hasta);

        assertEquals(1, reporte.solicitudes());
        assertEquals(0, reporte.informes());
    }

    @Test
    void agrupaDistintasOperacionesDelMismoDia()
            throws Exception {

        crearAnulada(
                desde.atTime(8, 0),
                desde.atTime(10, 0));

        SolicitudPrueba solicitud = crearSolicitud(
                desde.atTime(9, 0));

        crearInforme(solicitud, desde.atTime(12, 0));

        ReporteUso reporte = servicio.generar(
                admin, desde, hasta);

        assertEquals(1, reporte.detalle().size());

        ActividadDiaria dia = reporte.detalle().get(0);

        assertEquals(2, dia.solicitudes());
        assertEquals(1, dia.anulaciones());
        assertEquals(1, dia.informes());
    }

    @Test
    void ordenaElDetallePorFecha()
            throws Exception {

        crearSolicitud(hasta.atTime(10, 0));

        crearSolicitud(desde.atTime(10, 0));

        crearSolicitud(desde.plusDays(1).atTime(10, 0));

        ReporteUso reporte = servicio.generar(
                admin, desde, hasta);

        assertEquals("2026-12-01",
                reporte.detalle().get(0).fecha());

        assertEquals("2026-12-02",
                reporte.detalle().get(1).fecha());

        assertEquals("2026-12-03",
                reporte.detalle().get(2).fecha());
    }

    @Test
    void permiteConsultarUnSoloDia()
            throws Exception {

        crearSolicitud(desde.atTime(10, 0));

        ReporteUso reporte = servicio.generar(
                admin, desde, desde);

        assertEquals(1, reporte.solicitudes());
        assertEquals(1, reporte.detalle().size());
    }

    @Test
    void rechazaIntervaloIncorrecto() {

        assertThrows(DatosInvalidosException.class,
                () -> servicio.generar(admin, hasta, desde));
    }

    @Test
    void rechazaFechasNulas() {

        assertThrows(DatosInvalidosException.class,
                () -> servicio.generar(admin, null, hasta));

        assertThrows(DatosInvalidosException.class,
                () -> servicio.generar(admin, desde, null));
    }

    @Test
    void impideAccesoAlMedico() {

        assertThrows(SinPermisoException.class,
                () -> servicio.generar(medico, desde, hasta));
    }

    @Test
    void impideAccesoAlPaciente() {

        Usuario paciente = new Usuario(
                "paciente", Rol.PACIENTE);

        assertThrows(SinPermisoException.class,
                () -> servicio.generar(paciente, desde, hasta));
    }

    @Test
    void impideAccesoAlPersonalAdministrativo() {

        Usuario administrativo = new Usuario(
                "administrativo",
                Rol.PERSONAL_ADMINISTRATIVO);

        assertThrows(SinPermisoException.class,
                () -> servicio.generar(
                        administrativo, desde, hasta));
    }

    @Test
    void rechazaUsuarioNulo() {

        assertThrows(SinPermisoException.class,
                () -> servicio.generar(null, desde, hasta));
    }

    @Test
    void detalleDelReporteNoEsModificable()
            throws Exception {

        crearSolicitud(desde.atTime(10, 0));

        ReporteUso reporte = servicio.generar(
                admin, desde, hasta);

        assertThrows(
                UnsupportedOperationException.class,
                () -> reporte.detalle().clear());
    }
}