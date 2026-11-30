package informe;

import java.time.LocalDateTime;

/**
 * CU15 - Cliente. Solicitud de prueba realizada que todavia no tiene informe,
 * tal como la devuelve GET /informes/pendientes (D-050). No incluye datos clinicos.
 */
public record SolicitudPendienteInforme(
        long solicitudId,
        long pacienteId,
        long tipoPruebaId,
        LocalDateTime fechaSolicitud) {
}
