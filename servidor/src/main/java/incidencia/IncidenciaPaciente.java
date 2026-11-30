package incidencia;

import java.time.LocalDateTime;

/**
 * CU07: Incidencia comunicada por un paciente
 */

public record IncidenciaPaciente(
        Long id,
        long pacienteId,
        String descripcion,
        LocalDateTime fechaHora,
        Long citaId) {
}
