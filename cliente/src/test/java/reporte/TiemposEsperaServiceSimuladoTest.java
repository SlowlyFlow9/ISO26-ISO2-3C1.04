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
import solicitud.Prioridad;

class TiemposEsperaServiceSimuladoTest {

    private static final Usuario ADMIN =
            new Usuario("admin", Rol.PERSONAL_ADMINISTRATIVO);
    private static final LocalDate DESDE =
            LocalDate.of(2026, 12, 1);
    private static final LocalDate HASTA =
            LocalDate.of(2026, 12, 3);

    @Test
    void filtraPorTipoYPrioridad() throws Exception {
        var service = new TiemposEsperaServiceSimulado(List.of(
                new InformeTiemposEspera.GrupoTiemposEspera(
                        7, Prioridad.URGENTE, 2, 1.25, 1, 0.5),
                new InformeTiemposEspera.GrupoTiemposEspera(
                        8, Prioridad.ORDINARIA, 1, 2.0, 0, null)));

        var informe = service.consultar(
                ADMIN, DESDE, HASTA, 7L, Prioridad.URGENTE);

        assertEquals("2026-12-01", informe.desde());
        assertEquals("2026-12-03", informe.hasta());
        assertEquals(1, informe.grupos().size());
        assertEquals(7, informe.grupos().get(0).tipoPruebaId());
    }

    @Test
    void devuelveVacioSiNoHayGruposQueCoincidan()
            throws Exception {
        var service = new TiemposEsperaServiceSimulado(List.of(
                new InformeTiemposEspera.GrupoTiemposEspera(
                        7, Prioridad.URGENTE, 2, 1.25, 1, 0.5)));

        assertTrue(service.consultar(
                ADMIN, DESDE, HASTA, 8L, null)
                .grupos().isEmpty());
    }

    @Test
    void servicioPorDefectoIncluyeDatosDeDemostracion()
            throws Exception {
        var informe = new TiemposEsperaServiceSimulado()
                .consultar(ADMIN, DESDE, HASTA, null, null);

        assertEquals(2, informe.grupos().size());
    }

    @Test
    void exigePermisoYPeriodoValido() {
        var service = new TiemposEsperaServiceSimulado(List.of());
        assertThrows(SinPermisoException.class,
                () -> service.consultar(
                        new Usuario("medico", Rol.MEDICO),
                        DESDE, HASTA, null, null));
        assertThrows(IllegalArgumentException.class,
                () -> service.consultar(
                        ADMIN, HASTA, DESDE, null, null));
        assertThrows(IllegalArgumentException.class,
                () -> service.consultar(
                        ADMIN, DESDE, HASTA, 0L, null));
    }
}
