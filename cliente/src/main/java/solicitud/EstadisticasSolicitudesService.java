package solicitud;

import java.time.LocalDate;

import paciente.SinPermisoException;
import paciente.Usuario;

/** Contrato cliente para consultar estadísticas de solicitudes (CU21, D-061). */
public interface EstadisticasSolicitudesService {

    EstadisticasSolicitudes consultar(
            Usuario usuario,
            LocalDate desde,
            LocalDate hasta) throws SinPermisoException;
}
