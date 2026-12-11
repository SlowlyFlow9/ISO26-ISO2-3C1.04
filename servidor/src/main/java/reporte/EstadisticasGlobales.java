package reporte;

/** CU43: estadísticas globales del sistema. */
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