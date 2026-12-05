package solicitud;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

/** Valida el periodo y la identidad para consultar estadísticas (CU21). */
public final class ValidadorEstadisticasSolicitudes {

    private ValidadorEstadisticasSolicitudes() { }

    public static LocalDate leerFechaOpcional(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(texto.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(
                    "Introduce las fechas en formato AAAA-MM-DD", e);
        }
    }

    public static void validarPeriodo(LocalDate desde, LocalDate hasta) {
        if ((desde == null) != (hasta == null)) {
            throw new IllegalArgumentException(
                    "Indica ambas fechas o deja las dos vacías");
        }
        if (desde != null && desde.isAfter(hasta)) {
            throw new IllegalArgumentException(
                    "La fecha inicial no puede ser posterior a la final");
        }
    }

    public static boolean disponiblePara(Usuario usuario) {
        return usuario != null
                && usuario.nombre() != null
                && !usuario.nombre().isBlank()
                && usuario.rol() == Rol.MEDICO
                && usuario.medicoId() != null
                && usuario.medicoId() > 0;
    }

    public static void comprobarPermiso(Usuario usuario)
            throws SinPermisoException {
        if (!disponiblePara(usuario)) {
            throw new SinPermisoException(
                    "Solo un médico identificado puede consultar estadísticas");
        }
    }
}
