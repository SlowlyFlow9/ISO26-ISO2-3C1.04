package incidencia;

import java.util.Optional;

/**
 * CU07: contrato del repositorio de incidencias
 */
public interface IncidenciasPacienteRepositorio {

    IncidenciaPaciente guardar(IncidenciaPaciente incidencia);

    Optional<IncidenciaPaciente> buscarPorId(long id);
}
