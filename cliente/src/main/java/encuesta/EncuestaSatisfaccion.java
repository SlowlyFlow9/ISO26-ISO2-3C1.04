package encuesta;

import java.time.LocalDateTime;

/**
 * CU08: Encuesta de satisfacción registrada por el servidor.
 */

public record EncuestaSatisfaccion(
        Long id,
        long pacienteId,
        long citaId,
        int puntuacion,
        String comentario,
        LocalDateTime fechaHora) {
}
