package reporte;

import java.util.List;

/** Informe de cancelaciones de citas del CU32 (D-067). */
public record InformeCancelaciones(
        String desde,
        String hasta,
        long totalCancelaciones,
        List<CancelacionesDia> detalle) {

    public InformeCancelaciones {
        detalle = List.copyOf(detalle);
    }

    public record CancelacionesDia(
            String fecha,
            long cancelaciones) {
    }
}