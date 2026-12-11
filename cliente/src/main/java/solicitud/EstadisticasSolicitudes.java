package solicitud;

import java.util.List;

/** Estadísticas agregadas de las solicitudes del médico (CU21, D-061). */
public record EstadisticasSolicitudes(
        long totalSolicitudes,
        List<ConteoEstado> porEstado,
        List<ConteoTipoPrueba> porTipoPrueba,
        List<ConteoPrioridad> porPrioridad) {

    public EstadisticasSolicitudes {
        porEstado = List.copyOf(porEstado);
        porTipoPrueba = List.copyOf(porTipoPrueba);
        porPrioridad = List.copyOf(porPrioridad);
    }

    public record ConteoEstado(EstadoSolicitud estado, long cantidad) { }

    public record ConteoTipoPrueba(long tipoPruebaId, long cantidad) { }

    public record ConteoPrioridad(Prioridad prioridad, long cantidad) { }
}
