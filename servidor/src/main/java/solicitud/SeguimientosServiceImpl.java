package solicitud;

import java.util.Comparator;
import java.util.List;

import cita.IdentidadPaciente;
import cita.PacienteNoVinculadoException;
import paciente.ControlAcceso;
import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

/**
 * CU09: Seguimientos del paciente, sin anulados y del más reciente
 * al más antiguo (D-059).
 */

public class SeguimientosServiceImpl implements SeguimientosService {

    private final SolicitudesRepositorio solicitudes;
    private final IdentidadPaciente identidadPaciente;

    public SeguimientosServiceImpl(
            SolicitudesRepositorio solicitudes,
            IdentidadPaciente identidadPaciente) {

        if (solicitudes == null || identidadPaciente == null) {
            throw new IllegalArgumentException(
                    "Las dependencias son obligatorias");
        }

        this.solicitudes = solicitudes;
        this.identidadPaciente = identidadPaciente;
    }

    @Override
    public List<SolicitudPrueba> listarMisSeguimientos(Usuario solicitante)
            throws SinPermisoException,
                   PacienteNoVinculadoException {

        ControlAcceso.exigir(solicitante, Rol.PACIENTE);

        long pacienteId = identidadPaciente.obtenerPacienteId(solicitante);

        return solicitudes.todas().stream()
                .filter(s -> s.getPacienteId() == pacienteId)
                .filter(SolicitudPrueba::esSeguimiento)
                .filter(s -> s.getEstado() != EstadoSolicitud.ANULADA)
                .sorted(Comparator
                        .comparing(SolicitudPrueba::getFechaSolicitud,
                                Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(SolicitudPrueba::getId,
                                Comparator.reverseOrder()))
                .toList();
    }
}
