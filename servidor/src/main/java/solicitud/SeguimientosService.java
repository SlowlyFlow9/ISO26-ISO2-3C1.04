package solicitud;

import java.util.List;

import cita.PacienteNoVinculadoException;
import paciente.SinPermisoException;
import paciente.Usuario;

/**
 * CU09: Consulta de las pruebas de seguimiento por el paciente (D-057).
 */

public interface SeguimientosService {

    List<SolicitudPrueba> listarMisSeguimientos(Usuario solicitante)
            throws SinPermisoException,
                   PacienteNoVinculadoException;
}
