package solicitud;

import java.util.List;

import paciente.SinPermisoException;
import paciente.Usuario;

/**
 * CU09 y CU10: Pruebas de seguimiento del paciente (D-059)
 * y sus revisiones periódicas (D-060).
 */

public interface SeguimientosService {

    List<SolicitudPrueba> listarMisSeguimientos(Usuario usuario)
            throws SinPermisoException;

    List<RevisionPeriodica> listarMisRevisiones(Usuario usuario)
            throws SinPermisoException;
}
