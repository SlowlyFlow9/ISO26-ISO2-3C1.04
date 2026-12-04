package reporte;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

class ValidadorReporteUsoTest {

    @Test
    void aceptaFechaValida() {

        assertEquals(
                LocalDate.of(2026, 12, 1),
                ValidadorReporteUso.leerFecha("2026-12-01"));
    }

    @Test
    void eliminaEspaciosSobrantes() {

        assertEquals(
                LocalDate.of(2026, 12, 1),
                ValidadorReporteUso.leerFecha(" 2026-12-01 "));
    }

    @Test
    void rechazaFechasVaciasONulas() {

        assertThrows(IllegalArgumentException.class,
                () -> ValidadorReporteUso.leerFecha(" "));

        assertThrows(IllegalArgumentException.class,
                () -> ValidadorReporteUso.leerFecha(null));
    }

    @Test
    void rechazaFechasIncorrectas() {

        assertThrows(IllegalArgumentException.class,
                () -> ValidadorReporteUso.leerFecha("01/12/2026"));

        assertThrows(IllegalArgumentException.class,
                () -> ValidadorReporteUso.leerFecha("2026-02-30"));
    }

    @Test
    void aceptaIntervalosValidos() {

        LocalDate desde = LocalDate.of(2026, 12, 1);
        LocalDate hasta = LocalDate.of(2026, 12, 3);

        assertDoesNotThrow(
                () -> ValidadorReporteUso.validarPeriodo(
                        desde, hasta));

        assertDoesNotThrow(
                () -> ValidadorReporteUso.validarPeriodo(
                        desde, desde));
    }

    @Test
    void rechazaIntervalosInvalidos() {

        LocalDate desde = LocalDate.of(2026, 12, 1);
        LocalDate hasta = LocalDate.of(2026, 12, 3);

        assertThrows(IllegalArgumentException.class,
                () -> ValidadorReporteUso.validarPeriodo(
                        hasta, desde));

        assertThrows(IllegalArgumentException.class,
                () -> ValidadorReporteUso.validarPeriodo(
                        null, hasta));

        assertThrows(IllegalArgumentException.class,
                () -> ValidadorReporteUso.validarPeriodo(
                        desde, null));
    }

    @Test
    void compruebaPermisos() {

        Usuario admin = new Usuario(
                "admin", Rol.ADMINISTRADOR);

        Usuario medico = new Usuario(
                "medico", Rol.MEDICO);

        assertDoesNotThrow(
                () -> ValidadorReporteUso.comprobarPermiso(admin));

        assertThrows(SinPermisoException.class,
                () -> ValidadorReporteUso.comprobarPermiso(medico));

        assertThrows(SinPermisoException.class,
                () -> ValidadorReporteUso.comprobarPermiso(null));

        assertThrows(SinPermisoException.class,
                () -> ValidadorReporteUso.comprobarPermiso(
                        new Usuario(null, Rol.ADMINISTRADOR)));

        assertThrows(SinPermisoException.class,
                () -> ValidadorReporteUso.comprobarPermiso(
                        new Usuario(" ", Rol.ADMINISTRADOR)));
    }
}