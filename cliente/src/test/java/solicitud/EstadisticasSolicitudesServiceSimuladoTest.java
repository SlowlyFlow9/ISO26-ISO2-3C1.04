package solicitud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

class EstadisticasSolicitudesServiceSimuladoTest {

    private final EstadisticasSolicitudesService servicio =
            new EstadisticasSolicitudesServiceSimulado();
    private final Usuario medico =
            new Usuario("medico", Rol.MEDICO, 1L);

    @Test
    void devuelveEstadisticasDeDemostracion() throws Exception {
        EstadisticasSolicitudes resultado =
                servicio.consultar(medico, null, null);

        assertEquals(4, resultado.totalSolicitudes());
        assertEquals(3, resultado.porEstado().size());
        assertEquals(2, resultado.porTipoPrueba().size());
        assertEquals(3, resultado.porPrioridad().size());
    }

    @Test
    void filtraLasSolicitudesPorPeriodo() throws Exception {
        LocalDate hoy = LocalDate.now();

        EstadisticasSolicitudes resultado = servicio.consultar(
                medico, hoy, hoy);

        assertEquals(2, resultado.totalSolicitudes());

        EstadisticasSolicitudes vacio = servicio.consultar(
                medico, hoy.plusDays(20), hoy.plusDays(21));
        assertEquals(0, vacio.totalSolicitudes());
        assertTrue(vacio.porEstado().isEmpty());
    }

    @Test
    void rechazaUsuariosSinPermiso() {
        assertThrows(SinPermisoException.class,
                () -> servicio.consultar(
                        new Usuario("admin", Rol.ADMINISTRADOR, 1L),
                        null, null));
    }
}
