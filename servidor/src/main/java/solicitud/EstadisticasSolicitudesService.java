package solicitud;

import java.time.LocalDate;

import paciente.DatosInvalidosException;
import paciente.SinPermisoException;
import paciente.Usuario;

/** Consulta estadísticas de solicitudes por médico (CU21, D-061). */
public interface EstadisticasSolicitudesService {

    EstadisticasSolicitudes consultar(
            Usuario solicitante,
            LocalDate desde,
            LocalDate hasta)
            throws SinPermisoException, DatosInvalidosException;
}
