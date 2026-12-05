package reporte;

import java.util.List;

import solicitud.Prioridad;

/** Resultado agregado de los tiempos de espera de solicitudes (CU31, D-063). */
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
