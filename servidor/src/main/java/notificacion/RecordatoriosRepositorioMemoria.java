package notificacion;

import java.util.HashSet;
import java.util.Set;

/**
 * CU49 - Citas avisadas en memoria (D-024): se pierden al reiniciar el servidor (D-073).
 */
public class RecordatoriosRepositorioMemoria implements RecordatoriosRepositorio {

    private final Set<Long> citasAvisadas = new HashSet<>();

    @Override
    public synchronized boolean avisada(long citaId) {
        return citasAvisadas.contains(citaId);
    }

    @Override
    public synchronized void marcarAvisada(long citaId) {
        citasAvisadas.add(citaId);
    }
}
