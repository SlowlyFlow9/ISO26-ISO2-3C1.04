package auditoria;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import paciente.ControlAcceso;
import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

public class AuditoriaAccesosServiceImpl
        implements AuditoriaAccesosService {

    private final AccesosAuditoriaRepositorio repositorio;
    private final Clock reloj;

    public AuditoriaAccesosServiceImpl(
            AccesosAuditoriaRepositorio repositorio) {
        this(repositorio, Clock.systemDefaultZone());
    }

    AuditoriaAccesosServiceImpl(
            AccesosAuditoriaRepositorio repositorio,
            Clock reloj) {
        if (repositorio == null || reloj == null) {
            throw new IllegalArgumentException(
                    "El repositorio y el reloj son obligatorios");
        }
        this.repositorio = repositorio;
        this.reloj = reloj;
    }

    @Override
    public void registrar(
            String usuario,
            String rol,
            String operacion,
            String recurso,
            Long recursoId,
            ResultadoAcceso resultado) {
        if (operacion == null || operacion.isBlank()
                || recurso == null || recurso.isBlank()
                || resultado == null
                || recursoId != null && recursoId <= 0) {
            throw new IllegalArgumentException(
                    "Los metadatos del acceso no son válidos");
        }

        repositorio.guardar(new AccesoClinico(
                0,
                normalizar(usuario, "desconocido"),
                normalizar(rol, "DESCONOCIDO"),
                LocalDateTime.now(reloj),
                operacion,
                recurso,
                recursoId,
                resultado));
    }

    @Override
    public List<AccesoClinico> consultar(
            Usuario solicitante)
            throws SinPermisoException {
        ControlAcceso.exigir(solicitante, Rol.ADMINISTRADOR);
        return repositorio.listar();
    }

    private static String normalizar(
            String valor,
            String valorDesconocido) {
        return valor == null || valor.isBlank()
                ? valorDesconocido
                : valor.trim();
    }
}
