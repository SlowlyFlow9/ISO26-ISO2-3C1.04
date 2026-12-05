package reporte;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;

import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

class OcupacionAgendasServiceSimuladoTest {

    private static final Usuario ADMIN =
            new Usuario("admin", Rol.PERSONAL_ADMINISTRATIVO);
    private static final LocalDate DESDE =
            LocalDate.of(2026, 12, 1);
    private static final LocalDate HASTA =
            LocalDate.of(2026, 12, 3);

    @Test
    void filtraPorPeriodoYFiltrosOpcionales() throws Exception {
        var service = new OcupacionAgendasServiceSimulado(List.of(
                new InformeOcupacionAgendas.OcupacionAgenda(
                        1, 10, "2026-12-01", 1, 2, 50.0),
                new InformeOcupacionAgendas.OcupacionAgenda(
                        2, 20, "2026-12-03", 0, 0, null),
                new InformeOcupacionAgendas.OcupacionAgenda(
                        3, 10, "2026-12-04", 1, 1, 100.0)));

        var informe = service.consultar(
                ADMIN, DESDE, HASTA, 10L, null);

        assertEquals("2026-12-01", informe.desde());
        assertEquals("2026-12-03", informe.hasta());
        assertEquals(1, informe.agendas().size());
        assertEquals(1, informe.agendas().get(0).agendaId());
    }

    @Test
    void incluyeLosLimitesYPermiteFiltrarPorAgenda()
            throws Exception {
        var filas = List.of(
                new InformeOcupacionAgendas.OcupacionAgenda(
                        1, 10, "2026-12-01", 1, 2, 50.0),
                new InformeOcupacionAgendas.OcupacionAgenda(
                        2, 20, "2026-12-03", 0, 0, null));
        var service = new OcupacionAgendasServiceSimulado(filas);

        var informe = service.consultar(
                ADMIN, DESDE, HASTA, null, 2L);

        assertEquals(1, informe.agendas().size());
        assertEquals(2, informe.agendas().get(0).agendaId());
    }

    @Test
    void devuelveVacioSiNoHayAgendasEnElPeriodo()
            throws Exception {
        var service = new OcupacionAgendasServiceSimulado(List.of(
                new InformeOcupacionAgendas.OcupacionAgenda(
                        1, 10, "2026-11-30", 1, 2, 50.0)));

        assertTrue(service.consultar(
                ADMIN, DESDE, HASTA, null, null)
                .agendas().isEmpty());
    }

    @Test
    void exigePermisoYPeriodoValido() {
        var service = new OcupacionAgendasServiceSimulado(List.of());
        assertThrows(SinPermisoException.class,
                () -> service.consultar(
                        new Usuario("medico", Rol.MEDICO),
                        DESDE, HASTA, null, null));
        assertThrows(IllegalArgumentException.class,
                () -> service.consultar(
                        ADMIN, HASTA, DESDE, null, null));
    }

    @Test
    void servicioPorDefectoProporcionaDatosDeDemostracion()
            throws Exception {
        var informe = new OcupacionAgendasServiceSimulado()
                .consultar(ADMIN,
                        LocalDate.now().withDayOfMonth(1),
                        LocalDate.now(), null, null);

        assertEquals(2, informe.agendas().size());
    }
}
