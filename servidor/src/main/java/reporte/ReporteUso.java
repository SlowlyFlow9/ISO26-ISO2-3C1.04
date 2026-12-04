package reporte;

import java.util.List;

/** CU44: reporte de uso para un periodo de fechas. */
public record ReporteUso(
        String desde,
        String hasta,
        long solicitudes,
        long anulaciones,
        long informes,
        List<ActividadDiaria> detalle) {

    public ReporteUso {
        detalle = List.copyOf(detalle);
    }
}