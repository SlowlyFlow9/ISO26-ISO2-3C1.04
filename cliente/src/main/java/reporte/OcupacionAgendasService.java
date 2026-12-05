package reporte;

import java.time.LocalDate;

import paciente.SinPermisoException;
import paciente.Usuario;

/** Contrato cliente para consultar informes de ocupación de agendas. */
public interface OcupacionAgendasService {

    InformeOcupacionAgendas consultar(
            Usuario usuario,
            LocalDate desde,
            LocalDate hasta,
            Long medicoId,
            Long agendaId)
            throws SinPermisoException;
}
