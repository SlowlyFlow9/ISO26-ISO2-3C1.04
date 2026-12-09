package reporte;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

class ValidadorCancelacionesTest {

    private final LocalDate fecha =
            LocalDate.of(2026, 12, 1);

    @Test
    void aceptaFechaValida() {

        assertEquals(fecha,
                ValidadorCancelaciones.leerFecha("2026-12-01"));
    }

    @Test
    void aceptaFechaConEspacios() {

        assertEquals(fecha,
                ValidadorCancelaciones.leerFecha(" 2026-12-01 "));
    }

    @Test
    void rechazaFechaNula() {

        assertThrows(IllegalArgumentException.class,
                () -> ValidadorCancelaciones.leerFecha(null));
    }

    @Test
    void rechazaFechaVacia() {

        assertThrows(IllegalArgumentException.class,
                () -> ValidadorCancelaciones.leerFecha(" "));
    }

    @Test
    void rechazaFormatoIncorrecto() {

        assertThrows(IllegalArgumentException.class,
                () -> ValidadorCancelaciones.leerFecha("01/12/2026"));
    }

    @Test
    void rechazaFechaInexistente() {

        assertThrows(IllegalArgumentException.class,
                () -> ValidadorCancelaciones.leerFecha("2026-02-30"));
    }

    @Test
    void aceptaPeriodoValido() {

        assertDoesNotThrow(
                () -> ValidadorCancelaciones.validarPeriodo(
                        fecha, fecha.plusDays(5)));
    }

    @Test
    void aceptaPeriodoDeUnSoloDia() {

        assertDoesNotThrow(
                () -> ValidadorCancelaciones.validarPeriodo(
                        fecha, fecha));
    }

    @Test
    void rechazaPeriodoInvertido() {

        assertThrows(IllegalArgumentException.class,
                () -> ValidadorCancelaciones.validarPeriodo(
                        fecha.plusDays(5), fecha));
    }

    @Test
    void rechazaFechaInicialNula() {

        assertThrows(IllegalArgumentException.class,
                () -> ValidadorCancelaciones.validarPeriodo(
                        null, fecha));
    }

    @Test
    void rechazaFechaFinalNula() {

        assertThrows(IllegalArgumentException.class,
                () -> ValidadorCancelaciones.validarPeriodo(
                        fecha, null));
    }

    @Test
    void permitePersonalAdministrativo() {

        Usuario usuario = new Usuario(
                "aitana", Rol.PERSONAL_ADMINISTRATIVO);

        assertTrue(
                ValidadorCancelaciones.disponiblePara(usuario));

        assertDoesNotThrow(
                () -> ValidadorCancelaciones.comprobarPermiso(usuario));
    }

    @Test
    void rechazaUsuarioNulo() {

        assertFalse(
                ValidadorCancelaciones.disponiblePara(null));

        assertThrows(SinPermisoException.class,
                () -> ValidadorCancelaciones.comprobarPermiso(null));
    }

    @Test
    void rechazaOtrosRoles() {

        for (Rol rol : Rol.values()) {

            if (rol != Rol.PERSONAL_ADMINISTRATIVO) {

                Usuario usuario =
                        new Usuario("usuario", rol);

                assertFalse(
                        ValidadorCancelaciones.disponiblePara(usuario));

                assertThrows(SinPermisoException.class,
                        () -> ValidadorCancelaciones
                                .comprobarPermiso(usuario));
            }
        }
    }
}
