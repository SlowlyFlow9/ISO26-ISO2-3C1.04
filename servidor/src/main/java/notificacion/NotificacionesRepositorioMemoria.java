package notificacion;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class NotificacionesRepositorioMemoria
        implements NotificacionesRepositorio {

    private final Map<Long, Notificacion> notificaciones =
            new LinkedHashMap<>();

    // CU49: siguiente id libre para las notificaciones que llegan con id 0.
    private long siguienteId = 1;

    @Override
    public synchronized Notificacion guardar(
            Notificacion notificacion) {
        if (notificacion == null) {
            throw new IllegalArgumentException(
                    "La notificación es obligatoria");
        }

        // CU49: una notificación con id 0 recibe un id nuevo;
        // las que ya traen id lo conservan, como hasta ahora.
        Notificacion guardada = notificacion.id() == 0
                ? new Notificacion(
                        siguienteId,
                        notificacion.pacienteId(),
                        notificacion.titulo(),
                        notificacion.mensaje(),
                        notificacion.fechaHora(),
                        notificacion.leida())
                : notificacion;
        siguienteId = Math.max(siguienteId, guardada.id() + 1);

        notificaciones.put(guardada.id(), guardada);
        return guardada;
    }

    @Override
    public synchronized List<Notificacion> listarPorPaciente(
            long pacienteId) {
        return notificaciones.values().stream()
                .filter(notificacion ->
                        notificacion.pacienteId() == pacienteId)
                .toList();
    }
}
