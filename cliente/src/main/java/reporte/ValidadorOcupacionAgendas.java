package reporte;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

/** Validaciones del formulario de informes de ocupación (D-013, D-062). */
public final class ValidadorOcupacionAgendas {

    private ValidadorOcupacionAgendas() {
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

    public static Long leerIdOpcional(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        try {
            long id = Long.parseLong(texto.trim());
            if (id <= 0) {
                throw new IllegalArgumentException(
                        "El identificador debe ser positivo");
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

    public static void validarFiltros(
            Long medicoId,
            Long agendaId) {
        if (medicoId != null && medicoId <= 0
                || agendaId != null && agendaId <= 0) {
            throw new IllegalArgumentException(
                    "Los identificadores deben ser positivos");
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
