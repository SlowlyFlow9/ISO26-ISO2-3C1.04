package solicitud;

import java.time.LocalDateTime;

/**
 * CU50: necesidad creada por el temporizador para una cita periodica.
 */
public record NecesidadCitaPeriodica(
        long solicitudOrigenId,
        long solicitudGeneradaId,
        long pacienteId,
        long tipoPruebaId,
        LocalDateTime fechaNecesidad) {
}
