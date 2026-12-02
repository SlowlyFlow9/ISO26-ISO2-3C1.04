package informe;

import java.time.LocalDateTime;

/**
 * CU16 - Cliente. Resumen de un informe en la lista de informes de un paciente,
 * tal como lo devuelve GET /informes?pacienteId= (D-051). No incluye los textos del informe.
 */
public record ResumenInforme(
        long id,
        long solicitudId,
        long tipoPruebaId,
        String realizadoPor,
        LocalDateTime fechaCreacion) {
}
