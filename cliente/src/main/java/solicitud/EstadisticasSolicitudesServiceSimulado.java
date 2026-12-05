package solicitud;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import paciente.SinPermisoException;
import paciente.Usuario;

/** Estadísticas ficticias para probar la pantalla de CU21 sin servidor. */
public class EstadisticasSolicitudesServiceSimulado
        implements EstadisticasSolicitudesService {

    private final List<SolicitudDemo> solicitudes;

    public EstadisticasSolicitudesServiceSimulado() {
        LocalDate hoy = LocalDate.now();
        solicitudes = List.of(
                new SolicitudDemo(
                        hoy.minusDays(1),
                        EstadoSolicitud.PENDIENTE_CITACION,
                        5,
                        Prioridad.URGENTE),
                new SolicitudDemo(
                        hoy,
                        EstadoSolicitud.CITADA,
                        5,
                        Prioridad.URGENTE),
                new SolicitudDemo(
                        hoy,
                        EstadoSolicitud.ANULADA,
                        8,
                        Prioridad.ORDINARIA),
                new SolicitudDemo(
                        hoy.minusDays(7),
                        EstadoSolicitud.PENDIENTE_CITACION,
                        8,
                        Prioridad.PREFERENTE));
    }

    @Override
    public EstadisticasSolicitudes consultar(
            Usuario usuario,
            LocalDate desde,
            LocalDate hasta) throws SinPermisoException {
        ValidadorEstadisticasSolicitudes.comprobarPermiso(usuario);
        ValidadorEstadisticasSolicitudes.validarPeriodo(desde, hasta);

        Map<EstadoSolicitud, Long> estados =
                new EnumMap<>(EstadoSolicitud.class);
        Map<Long, Long> tipos = new TreeMap<>();
        Map<Prioridad, Long> prioridades =
                new EnumMap<>(Prioridad.class);
        long total = 0;

        for (SolicitudDemo solicitud : solicitudes) {
            if (desde != null
                    && (solicitud.fecha().isBefore(desde)
                            || solicitud.fecha().isAfter(hasta))) {
                continue;
            }
            total++;
            estados.merge(solicitud.estado(), 1L, Long::sum);
            tipos.merge(solicitud.tipoPruebaId(), 1L, Long::sum);
            prioridades.merge(solicitud.prioridad(), 1L, Long::sum);
        }

        return new EstadisticasSolicitudes(
                total,
                estados.entrySet().stream()
                        .sorted(Map.Entry.comparingByKey())
                        .map(entrada ->
                                new EstadisticasSolicitudes.ConteoEstado(
                                        entrada.getKey(), entrada.getValue()))
                        .toList(),
                tipos.entrySet().stream()
                        .map(entrada ->
                                new EstadisticasSolicitudes.ConteoTipoPrueba(
                                        entrada.getKey(), entrada.getValue()))
                        .toList(),
                prioridades.entrySet().stream()
                        .sorted(Map.Entry.comparingByKey())
                        .map(entrada ->
                                new EstadisticasSolicitudes.ConteoPrioridad(
                                        entrada.getKey(), entrada.getValue()))
                        .toList());
    }

    private record SolicitudDemo(
            LocalDate fecha,
            EstadoSolicitud estado,
            long tipoPruebaId,
            Prioridad prioridad) { }
}
