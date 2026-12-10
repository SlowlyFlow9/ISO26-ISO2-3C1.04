package auditoria;

import java.time.LocalDateTime;
import java.util.List;

import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

/** Datos de ejemplo para probar la pantalla sin conectar con el servidor. */
public class AuditoriaAccesosServiceSimulado
        implements AuditoriaAccesosService {

    private final List<AccesoClinico> accesos = List.of(
            new AccesoClinico(
                    1,
                    "medico",
                    Rol.MEDICO.name(),
                    LocalDateTime.now().minusMinutes(5),
                    "GET",
                    "/pacientes",
                    12L,
                    ResultadoAcceso.PERMITIDO),
            new AccesoClinico(
                    2,
                    "usuario",
                    Rol.PACIENTE.name(),
                    LocalDateTime.now().minusMinutes(2),
                    "GET",
                    "/imagenes",
                    null,
                    ResultadoAcceso.DENEGADO));

    @Override
    public List<AccesoClinico> listarAccesos(Usuario solicitante)
            throws SinPermisoException {
        if (solicitante == null
                || solicitante.nombre() == null
                || solicitante.nombre().isBlank()
                || solicitante.rol() != Rol.ADMINISTRADOR) {
            throw new SinPermisoException(
                    "Solo el administrador puede consultar la auditoría");
        }
        return accesos;
    }
}
