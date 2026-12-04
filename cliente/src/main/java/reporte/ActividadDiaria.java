package reporte;

/** CU44: actividad del sistema durante un día. */
public record ActividadDiaria(
        String fecha,
        long solicitudes,
        long anulaciones,
        long informes) {
}