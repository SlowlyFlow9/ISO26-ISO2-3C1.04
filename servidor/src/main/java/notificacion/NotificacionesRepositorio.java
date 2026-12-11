package notificacion;

import java.util.List;

public interface NotificacionesRepositorio {

    // Guarda una notificación; si su id es 0 se le asigna uno nuevo (CU49).
    Notificacion guardar(Notificacion notificacion);

    List<Notificacion> listarPorPaciente(long pacienteId);
}
