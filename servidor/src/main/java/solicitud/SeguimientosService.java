package solicitud;

import java.util.List;

import cita.PacienteNoVinculadoException;
import paciente.SinPermisoException;
import paciente.Usuario;

/**
 * CU09: Consulta de las pruebas de seguimiento por el paciente (D-059).
 */

public interface SeguimientosService {

    List<SolicitudPrueba> listarMisSeguimientos(Usuario solicitante)
            throws SinPermisoException,
                   PacienteNoVinculadoException;

    //CU10: calendario de las repeticiones de cada seguimiento (D-060)
    List<RevisionPeriodica> listarMisRevisiones(Usuario solicitante)
            throws SinPermisoException,
                   PacienteNoVinculadoException;
}
