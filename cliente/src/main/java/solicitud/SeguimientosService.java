package solicitud;

import java.util.List;

import paciente.SinPermisoException;
import paciente.Usuario;

/**
 * CU09: Pruebas de seguimiento del paciente (D-059).
 */

public interface SeguimientosService {

    List<SolicitudPrueba> listarMisSeguimientos(Usuario usuario)
            throws SinPermisoException;
}
