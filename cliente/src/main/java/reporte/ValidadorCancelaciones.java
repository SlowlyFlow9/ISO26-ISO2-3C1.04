package reporte;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

/** Validaciones del informe de cancelaciones (D-013, D-067). */
public final class ValidadorCancelaciones {

    private ValidadorCancelaciones() {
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

    public static boolean disponiblePara(Usuario usuario) {

        return usuario != null
                && usuario.nombre() != null
                && !usuario.nombre().isBlank()
                && usuario.rol() == Rol.PERSONAL_ADMINISTRATIVO;
    }

    public static void comprobarPermiso(Usuario usuario)
            throws SinPermisoException {

        if (!disponiblePara(usuario)) {
            throw new SinPermisoException(
                    "Se requiere Personal Administrativo");
        }
    }
}