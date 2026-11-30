package informe;

import java.time.LocalDateTime;

import solicitud.SolicitudPrueba;

/**
 * CU15 - Solicitud realizada que todavia no tiene informe, tal como la devuelve
 * GET /informes/pendientes (D-050). No incluye la indicacion clinica ni la justificacion.
 */
public record SolicitudPendienteInforme(
        long solicitudId,
        long pacienteId,
        long tipoPruebaId,
        LocalDateTime fechaSolicitud) {

    public static SolicitudPendienteInforme de(SolicitudPrueba solicitud) {
        return new SolicitudPendienteInforme(solicitud.getId(), solicitud.getPacienteId(),
                solicitud.getTipoPruebaId(), solicitud.getFechaSolicitud());
    }
}
