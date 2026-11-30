package incidencia;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * CU07: Repositorio de incidencias en memoria
 */

public class IncidenciasPacienteRepositorioMemoria
        implements IncidenciasPacienteRepositorio {

    private final Map<Long, IncidenciaPaciente> incidencias =
            new LinkedHashMap<>();

    private long siguienteId = 1;

    @Override
    public synchronized IncidenciaPaciente guardar(
            IncidenciaPaciente incidencia) {

        if (incidencia == null) {
            throw new IllegalArgumentException(
                    "La incidencia es obligatoria");
        }

        long id = siguienteId++;

        IncidenciaPaciente guardada =
                new IncidenciaPaciente(
                        id,
                        incidencia.pacienteId(),
                        incidencia.descripcion(),
                        incidencia.fechaHora(),
                        incidencia.citaId());

        incidencias.put(id, guardada);

        return guardada;
    }

    @Override
    public synchronized Optional<IncidenciaPaciente> buscarPorId(
            long id) {

        return Optional.ofNullable(incidencias.get(id));
    }
}
