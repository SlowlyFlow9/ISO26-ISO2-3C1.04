package reporte;

/** Estadísticas globales del sistema (CU43). */
public record EstadisticasGlobales(
        long totalPacientes,
        long pacientesActivos,
        long pacientesInactivos,
        long totalSolicitudes,
        long solicitudesPendientes,
        long solicitudesCitadas,
        long solicitudesRealizadas,
        long solicitudesAnuladas,
        long totalCitas,
        long citasProgramadas,
        long citasConfirmadas,
        long citasCanceladas,
        long citasRealizadas) {
}