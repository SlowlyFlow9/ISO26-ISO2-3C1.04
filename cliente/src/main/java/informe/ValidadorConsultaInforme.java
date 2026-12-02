package informe;

import java.util.ArrayList;
import java.util.List;

/**
 * CU16 - Cliente. Valida el formato del id de paciente antes de buscar sus informes.
 * Solo comprueba el formato (D-013); si el paciente existe lo comprueba el servidor (D-051).
 */
public final class ValidadorConsultaInforme {

    private ValidadorConsultaInforme() { }

    /** Devuelve la lista de errores; vacia si el texto es un id de paciente valido. */
    public static List<String> validarPacienteId(String texto) {
        List<String> errores = new ArrayList<>();
        if (texto == null || texto.isBlank()) {
            errores.add("Escribe el id del paciente");
            return errores;
        }
        try {
            if (Long.parseLong(texto.trim()) <= 0) {
                errores.add("El id del paciente debe ser un número positivo");
            }
        } catch (NumberFormatException e) {
            errores.add("El id del paciente debe ser un número positivo");
        }
        return errores;
    }

    /** Convierte el texto ya validado en el id del paciente. */
    public static long pacienteId(String texto) {
        if (!validarPacienteId(texto).isEmpty()) {
            throw new IllegalArgumentException("El id del paciente no es válido");
        }
        return Long.parseLong(texto.trim());
    }
}
