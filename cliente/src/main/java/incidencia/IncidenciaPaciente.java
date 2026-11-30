
package incidencia;

import java.time.LocalDateTime;

/**
 * CU07: Incidencia registrada por el servidor
 */

public record IncidenciaPaciente(
        Long id,
        long pacienteId,
        String descripcion,
        LocalDateTime fechaHora,
        Long citaId) {
}
