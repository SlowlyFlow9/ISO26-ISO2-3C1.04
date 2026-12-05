package reporte;

import java.util.List;

import solicitud.Prioridad;

/** Informe agregado de tiempos de espera recibido del servidor (CU31, D-063). */
public record InformeTiemposEspera(
        String desde,
        String hasta,
        List<GrupoTiemposEspera> grupos) {

    public InformeTiemposEspera {
        grupos = List.copyOf(grupos);
    }

    public record GrupoTiemposEspera(
            long tipoPruebaId,
            Prioridad prioridad,
            long solicitudesConCita,
            Double mediaDiasConCita,
            long solicitudesPendientes,
            Double mediaDiasPendientes) {
    }
}
