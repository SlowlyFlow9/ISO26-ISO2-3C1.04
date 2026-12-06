package auditoria;

import java.util.List;

import paciente.SinPermisoException;
import paciente.Usuario;

/** Contrato para consultar el registro de accesos clínicos. */
public interface AuditoriaAccesosService {

    List<AccesoClinico> listarAccesos(Usuario solicitante)
            throws SinPermisoException;
}
