package reporte;

import java.time.LocalDate;

import paciente.DatosInvalidosException;
import paciente.SinPermisoException;
import paciente.Usuario;

/** CU30: generación de informes de ocupación de agendas (D-062). */
public interface OcupacionAgendasService {

    InformeOcupacionAgendas generar(
            Usuario solicitante,
            LocalDate desde,
            LocalDate hasta,
            Long medicoId,
            Long agendaId)
            throws SinPermisoException, DatosInvalidosException;
}
