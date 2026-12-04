package encuesta;

import java.util.List;

/**
 * CU08: contrato del repositorio de encuestas de satisfacción.
 */
public interface EncuestasRepositorio {

    EncuestaSatisfaccion guardar(EncuestaSatisfaccion encuesta);

    boolean existePorCita(long citaId);

    List<EncuestaSatisfaccion> listarPorPaciente(long pacienteId);
}
