package encuesta;

import java.time.LocalDateTime;

/**
 * CU08: encuesta de satisfacción de un paciente sobre una prueba realizada (D-057).
 */
public record EncuestaSatisfaccion(
        Long id,
        long pacienteId,
        long citaId,
        int puntuacion,
        String comentario,
        LocalDateTime fechaHora) {
}
