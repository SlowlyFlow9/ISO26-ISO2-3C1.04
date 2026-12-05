package reporte;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

class ValidadorTiemposEsperaTest {

    @Test
    void leeFechaIsoYRechazaValoresVaciosOInvalidos() {
        assertEquals(LocalDate.of(2026, 12, 1),
                ValidadorTiemposEspera.leerFecha(" 2026-12-01 "));
        assertThrows(IllegalArgumentException.class,
                () -> ValidadorTiemposEspera.leerFecha(""));
        assertThrows(IllegalArgumentException.class,
                () -> ValidadorTiemposEspera.leerFecha(null));
        assertThrows(IllegalArgumentException.class,
                () -> ValidadorTiemposEspera.leerFecha("01/12/2026"));
        assertThrows(IllegalArgumentException.class,
                () -> ValidadorTiemposEspera.leerFecha("2026-02-30"));
    }

    @Test
    void validaPeriodoConLimitesInclusivos() {
        LocalDate dia = LocalDate.of(2026, 12, 1);
        assertDoesNotThrow(
                () -> ValidadorTiemposEspera.validarPeriodo(dia, dia));
        assertThrows(IllegalArgumentException.class,
                () -> ValidadorTiemposEspera.validarPeriodo(
                        dia.plusDays(1), dia));
        assertThrows(IllegalArgumentException.class,
                () -> ValidadorTiemposEspera.validarPeriodo(null, dia));
    }

    @Test
    void leeIdentificadorOpcionalPositivo() {
        assertNull(ValidadorTiemposEspera.leerTipoPruebaId(" "));
        assertEquals(25L,
                ValidadorTiemposEspera.leerTipoPruebaId(" 25 "));
        assertThrows(IllegalArgumentException.class,
                () -> ValidadorTiemposEspera.leerTipoPruebaId("0"));
        assertThrows(IllegalArgumentException.class,
                () -> ValidadorTiemposEspera.leerTipoPruebaId("-1"));
        assertThrows(IllegalArgumentException.class,
                () -> ValidadorTiemposEspera.leerTipoPruebaId("abc"));
    }

    @Test
    void compruebaPersonalAdministrativoIdentificado() {
        assertDoesNotThrow(() ->
                ValidadorTiemposEspera.comprobarPermiso(
                        new Usuario("admin",
                                Rol.PERSONAL_ADMINISTRATIVO)));
        assertThrows(SinPermisoException.class,
                () -> ValidadorTiemposEspera.comprobarPermiso(
                        new Usuario("medico", Rol.MEDICO)));
        assertThrows(SinPermisoException.class,
                () -> ValidadorTiemposEspera.comprobarPermiso(null));
        assertThrows(SinPermisoException.class,
                () -> ValidadorTiemposEspera.comprobarPermiso(
                        new Usuario(" ",
                                Rol.PERSONAL_ADMINISTRATIVO)));
    }
}
