package reporte;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

/** Validación de las fechas introducidas en el cliente. */
public final class ValidadorReporteUso {

    private ValidadorReporteUso() {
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
            LocalDate desde, LocalDate hasta) {

        if (desde == null || hasta == null) {

            throw new IllegalArgumentException(
                    "Las dos fechas son obligatorias");
        }

        if (desde.isAfter(hasta)) {

            throw new IllegalArgumentException(
                    "La fecha inicial no puede ser posterior a la final");
        }
    }

    public static void comprobarPermiso(Usuario usuario)
            throws SinPermisoException {

        if (usuario == null
                || usuario.nombre() == null
                || usuario.nombre().isBlank()
                || usuario.rol() != Rol.ADMINISTRADOR) {

            throw new SinPermisoException(
                    "Se requiere un Administrador del Sistema");
        }
    }
}