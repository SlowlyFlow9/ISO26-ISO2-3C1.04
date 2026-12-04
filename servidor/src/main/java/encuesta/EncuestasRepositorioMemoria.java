package encuesta;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * CU08: repositorio de encuestas en memoria (D-024).
 */
public class EncuestasRepositorioMemoria implements EncuestasRepositorio {

    private final Map<Long, EncuestaSatisfaccion> encuestas = new LinkedHashMap<>();

    private long siguienteId = 1;

    @Override
    public synchronized EncuestaSatisfaccion guardar(EncuestaSatisfaccion encuesta) {

        if (encuesta == null) {
            throw new IllegalArgumentException("La encuesta es obligatoria");
        }

        long id = siguienteId++;

        EncuestaSatisfaccion guardada = new EncuestaSatisfaccion(
                id,
                encuesta.pacienteId(),
                encuesta.citaId(),
                encuesta.puntuacion(),
                encuesta.comentario(),
                encuesta.fechaHora());

        encuestas.put(id, guardada);

        return guardada;
    }

    @Override
    public synchronized boolean existePorCita(long citaId) {

        return encuestas.values().stream()
                .anyMatch(encuesta -> encuesta.citaId() == citaId);
    }

    @Override
    public synchronized List<EncuestaSatisfaccion> listarPorPaciente(long pacienteId) {

        return encuestas.values().stream()
                .filter(encuesta -> encuesta.pacienteId() == pacienteId)
                .toList();
    }
}
