package reporte;

import java.util.List;

/** Informe de ocupación de agendas recibido del servidor (CU30, D-062). */
public record InformeOcupacionAgendas(
        String desde,
        String hasta,
        List<OcupacionAgenda> agendas) {

    public InformeOcupacionAgendas {
        agendas = List.copyOf(agendas);
    }

    public record OcupacionAgenda(
            long agendaId,
            long medicoId,
            String fecha,
            long huecosOcupados,
            long capacidad,
            Double porcentajeOcupacion) {
    }
}
