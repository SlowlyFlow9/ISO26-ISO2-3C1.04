package auditoria;

import java.util.ArrayList;
import java.util.List;

/**
 * CU40 - Registro de actividades en memoria (D-024): se pierde al reiniciar el servidor.
 */
public class ActividadesRepositorioMemoria implements ActividadesRepositorio {

    private final List<ActividadUsuario> actividades = new ArrayList<>();
    private long siguienteId = 1;

    @Override
    public synchronized ActividadUsuario guardar(ActividadUsuario actividad) {
        if (actividad == null) {
            throw new IllegalArgumentException("La actividad no puede ser nula");
        }
        if (actividad.id() < 0) {
            throw new IllegalArgumentException("El identificador no puede ser negativo");
        }
        ActividadUsuario guardada = actividad.id() == 0 ? actividad.conId(siguienteId++) : actividad;
        siguienteId = Math.max(siguienteId, guardada.id() + 1);
        actividades.add(guardada);
        return guardada;
    }

    @Override
    public synchronized List<ActividadUsuario> todas() {
        return List.copyOf(actividades);
    }
}
