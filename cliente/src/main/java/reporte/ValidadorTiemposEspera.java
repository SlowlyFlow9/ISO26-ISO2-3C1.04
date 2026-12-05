package reporte;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

/** Validaciones del formulario de tiempos de espera (D-013, D-063). */
public final class ValidadorTiemposEspera {

    private ValidadorTiemposEspera() {
    }

    public static LocalDate leerFecha(String texto) {
        if (texto == null || texto.isBlank()) {
            throw new IllegalArgumentException(
                    "Las dos fechas son obligatorias");
        }
        try {
            return LocalDate.parse(texto.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(
                    "Introduce las fechas en formato AAAA-MM-DD");
        }
    }

    public static Long leerTipoPruebaId(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        try {
            long id = Long.parseLong(texto.trim());
            if (id <= 0) {
                throw new IllegalArgumentException(
                        "El identificador del tipo de prueba debe ser positivo");
            }
            return id;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                    "El identificador debe ser un número entero positivo");
        }
    }

    public static void validarPeriodo(
            LocalDate desde,
            LocalDate hasta) {
        if (desde == null || hasta == null) {
            throw new IllegalArgumentException(
                    "Las dos fechas son obligatorias");
        }
        if (desde.isAfter(hasta)) {
            throw new IllegalArgumentException(
                    "La fecha inicial no puede ser posterior a la final");
        }
    }

    public static void validarTipoPruebaId(Long tipoPruebaId) {
        if (tipoPruebaId != null && tipoPruebaId <= 0) {
            throw new IllegalArgumentException(
                    "El identificador del tipo de prueba debe ser positivo");
        }
    }

    public static void comprobarPermiso(Usuario usuario)
            throws SinPermisoException {
        if (usuario == null
                || usuario.nombre() == null
                || usuario.nombre().isBlank()
                || usuario.rol() != Rol.PERSONAL_ADMINISTRATIVO) {
            throw new SinPermisoException(
                    "Se requiere Personal Administrativo");
        }
    }
}
