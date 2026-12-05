package reporte;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

class ValidadorOcupacionAgendasTest {

    @Test
    void leeFechasEnFormatoIso() {
        assertEquals(
                LocalDate.of(2026, 12, 1),
                ValidadorOcupacionAgendas.leerFecha(" 2026-12-01 "));
    }

    @Test
    void rechazaFechasVaciasOIncorrectas() {
        assertThrows(IllegalArgumentException.class,
                () -> ValidadorOcupacionAgendas.leerFecha(""));
        assertThrows(IllegalArgumentException.class,
                () -> ValidadorOcupacionAgendas.leerFecha(null));
        assertThrows(IllegalArgumentException.class,
                () -> ValidadorOcupacionAgendas.leerFecha("01/12/2026"));
        assertThrows(IllegalArgumentException.class,
                () -> ValidadorOcupacionAgendas.leerFecha("2026-02-30"));
    }

    @Test
    void validaPeriodoInclusivo() {
        LocalDate dia = LocalDate.of(2026, 12, 1);
        assertDoesNotThrow(
                () -> ValidadorOcupacionAgendas.validarPeriodo(dia, dia));
        assertThrows(IllegalArgumentException.class,
                () -> ValidadorOcupacionAgendas.validarPeriodo(
                        dia.plusDays(1), dia));
        assertThrows(IllegalArgumentException.class,
                () -> ValidadorOcupacionAgendas.validarPeriodo(null, dia));
    }

    @Test
    void leeFiltrosOpcionalesPositivos() {
        assertNull(ValidadorOcupacionAgendas.leerIdOpcional(" "));
        assertEquals(25L,
                ValidadorOcupacionAgendas.leerIdOpcional(" 25 "));
        assertThrows(IllegalArgumentException.class,
                () -> ValidadorOcupacionAgendas.leerIdOpcional("0"));
        assertThrows(IllegalArgumentException.class,
                () -> ValidadorOcupacionAgendas.leerIdOpcional("-1"));
        assertThrows(IllegalArgumentException.class,
                () -> ValidadorOcupacionAgendas.leerIdOpcional("abc"));
    }

    @Test
    void exigePersonalAdministrativoIdentificado() {
        assertDoesNotThrow(() ->
                ValidadorOcupacionAgendas.comprobarPermiso(
                        new Usuario("admin",
                                Rol.PERSONAL_ADMINISTRATIVO)));
        assertThrows(SinPermisoException.class,
                () -> ValidadorOcupacionAgendas.comprobarPermiso(
                        new Usuario("medico", Rol.MEDICO)));
        assertThrows(SinPermisoException.class,
                () -> ValidadorOcupacionAgendas.comprobarPermiso(null));
        assertThrows(SinPermisoException.class,
                () -> ValidadorOcupacionAgendas.comprobarPermiso(
                        new Usuario(" ", Rol.PERSONAL_ADMINISTRATIVO)));
    }
}
