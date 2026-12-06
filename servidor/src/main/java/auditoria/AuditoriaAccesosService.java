package auditoria;

import java.util.List;

import paciente.SinPermisoException;
import paciente.Usuario;

public interface AuditoriaAccesosService {

    void registrar(
            String usuario,
            String rol,
            String operacion,
            String recurso,
            Long recursoId,
            ResultadoAcceso resultado);

    List<AccesoClinico> consultar(
            Usuario solicitante)
            throws SinPermisoException;
}
