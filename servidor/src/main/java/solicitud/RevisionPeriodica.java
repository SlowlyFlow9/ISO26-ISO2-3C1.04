package solicitud;

import java.time.LocalDateTime;

/**
 * CU10: Una repetición de un seguimiento, calculada a partir de su cita (D-060).
 * fechaPrevista y citaId son nulos si la revisión aún no tiene fecha o cita.
 */

public record RevisionPeriodica(
        long solicitudId,
        long tipoPruebaId,
        int numero,
        int total,
        LocalDateTime fechaPrevista,
        Long citaId,
        Estado estado) {

    public enum Estado {
        PENDIENTE_CITA,
        CITADA,
        REALIZADA,
        PREVISTA
    }
}
