package solicitud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

class ValidadorEstadisticasSolicitudesTest {

    @Test
    void admiteFechasVaciasOFormatoIso() {
        assertNull(ValidadorEstadisticasSolicitudes.leerFechaOpcional(" "));
        assertEquals(LocalDate.of(2026, 12, 1),
                ValidadorEstadisticasSolicitudes.leerFechaOpcional(
                        " 2026-12-01 "));
    }

    @Test
    void rechazaFechaConFormatoIncorrecto() {
        assertThrows(IllegalArgumentException.class,
                () -> ValidadorEstadisticasSolicitudes
                        .leerFechaOpcional("01/12/2026"));
    }

    @Test
    void admitePeriodoOmitidoYExigeAmbosLimites() {
        ValidadorEstadisticasSolicitudes.validarPeriodo(null, null);

        assertThrows(IllegalArgumentException.class,
                () -> ValidadorEstadisticasSolicitudes.validarPeriodo(
                        LocalDate.of(2026, 12, 1), null));
        assertThrows(IllegalArgumentException.class,
                () -> ValidadorEstadisticasSolicitudes.validarPeriodo(
                        null, LocalDate.of(2026, 12, 3)));
    }

    @Test
    void rechazaPeriodoInvertido() {
        assertThrows(IllegalArgumentException.class,
                () -> ValidadorEstadisticasSolicitudes.validarPeriodo(
                        LocalDate.of(2026, 12, 3),
                        LocalDate.of(2026, 12, 1)));
    }

    @Test
    void permiteSoloMedicosConIdentificadorValido() throws Exception {
        Usuario medico = new Usuario("medico", Rol.MEDICO, 7L);

        assertTrue(ValidadorEstadisticasSolicitudes.disponiblePara(medico));
        ValidadorEstadisticasSolicitudes.comprobarPermiso(medico);
        assertFalse(ValidadorEstadisticasSolicitudes.disponiblePara(
                new Usuario("admin", Rol.ADMINISTRADOR, 7L)));
        assertFalse(ValidadorEstadisticasSolicitudes.disponiblePara(
                new Usuario("medico", Rol.MEDICO)));
        assertFalse(ValidadorEstadisticasSolicitudes.disponiblePara(null));

        assertThrows(SinPermisoException.class,
                () -> ValidadorEstadisticasSolicitudes.comprobarPermiso(
                        new Usuario("medico", Rol.MEDICO, 0L)));
    }
}
