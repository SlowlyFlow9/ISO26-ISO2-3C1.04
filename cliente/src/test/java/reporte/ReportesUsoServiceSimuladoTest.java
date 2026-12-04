package reporte;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

class ReportesUsoServiceSimuladoTest {

    private ReportesUsoService servicio;

    private final Usuario admin =
            new Usuario("admin", Rol.ADMINISTRADOR);

    private final LocalDate desde =
            LocalDate.of(2026, 12, 1);

    private final LocalDate hasta =
            LocalDate.of(2026, 12, 3);

    @BeforeEach
    void preparar() {

        servicio = new ReportesUsoServiceSimulado(
                List.of(
                    new ActividadDiaria(
                            "2026-12-03", 2, 1, 1),
                    new ActividadDiaria(
                            "2026-11-30", 10, 2, 5),
                    new ActividadDiaria(
                            "2026-12-01", 3, 0, 2),
                    new ActividadDiaria(
                            "2026-12-04", 8, 1, 4)
                ));
    }

    @Test
    void generaReporteConTotalesCorrectos()
            throws Exception {

        ReporteUso reporte = servicio.generar(
                admin, desde, hasta);

        assertEquals(5, reporte.solicitudes());
        assertEquals(1, reporte.anulaciones());
        assertEquals(3, reporte.informes());

        assertEquals("2026-12-01", reporte.desde());
        assertEquals("2026-12-03", reporte.hasta());
    }

    @Test
    void filtraYOrdenaActividadPorFecha()
            throws Exception {

        ReporteUso reporte = servicio.generar(
                admin, desde, hasta);

        assertEquals(2, reporte.detalle().size());

        assertEquals("2026-12-01",
                reporte.detalle().get(0).fecha());

        assertEquals("2026-12-03",
                reporte.detalle().get(1).fecha());
    }

    @Test
    void generaReporteSinActividad()
            throws Exception {

        LocalDate fecha = LocalDate.of(2026, 12, 10);

        ReporteUso reporte = servicio.generar(
                admin, fecha, fecha);

        assertEquals(0, reporte.solicitudes());
        assertEquals(0, reporte.anulaciones());
        assertEquals(0, reporte.informes());

        assertTrue(reporte.detalle().isEmpty());
    }

    @Test
    void permiteConsultarUnSoloDia()
            throws Exception {

        ReporteUso reporte = servicio.generar(
                admin, desde, desde);

        assertEquals(3, reporte.solicitudes());
        assertEquals(0, reporte.anulaciones());
        assertEquals(2, reporte.informes());

        assertEquals(1, reporte.detalle().size());
    }

    @Test
    void rechazaIntervaloInvertido() {

        assertThrows(IllegalArgumentException.class,
                () -> servicio.generar(admin, hasta, desde));
    }

    @Test
    void impideAccesoAUsuariosNoAutorizados() {

        Usuario medico = new Usuario(
                "medico", Rol.MEDICO);

        assertThrows(SinPermisoException.class,
                () -> servicio.generar(medico, desde, hasta));

        assertThrows(SinPermisoException.class,
                () -> servicio.generar(null, desde, hasta));
    }

    @Test
    void detalleNoEsModificable()
            throws Exception {

        ReporteUso reporte = servicio.generar(
                admin, desde, hasta);

        assertThrows(UnsupportedOperationException.class,
                () -> reporte.detalle().clear());
    }

    @Test
    void servicioPorDefectoContieneDatosDeDemostracion()
            throws Exception {

        ReportesUsoService simulado =
                new ReportesUsoServiceSimulado();

        LocalDate hoy = LocalDate.now();

        ReporteUso reporte = simulado.generar(
                admin, hoy.minusDays(2), hoy.plusDays(1));

        assertEquals(8, reporte.solicitudes());
        assertEquals(1, reporte.anulaciones());
        assertEquals(3, reporte.informes());
        assertEquals(2, reporte.detalle().size());
    }
}