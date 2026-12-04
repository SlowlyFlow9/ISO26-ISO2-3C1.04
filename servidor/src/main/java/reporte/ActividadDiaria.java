package reporte;

/** CU44: resumen de la actividad de un día. */
public record ActividadDiaria(
        String fecha,
        long solicitudes,
        long anulaciones,
        long informes) {
}