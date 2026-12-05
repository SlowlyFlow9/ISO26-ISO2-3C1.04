package reporte;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

import paciente.SinPermisoException;
import paciente.Usuario;

/** Servicio simulado de informes de ocupación de agendas. */
public class OcupacionAgendasServiceSimulado
        implements OcupacionAgendasService {

    private final List<InformeOcupacionAgendas.OcupacionAgenda> filas;

    public OcupacionAgendasServiceSimulado() {
        LocalDate hoy = LocalDate.now();
        this.filas = List.of(
                new InformeOcupacionAgendas.OcupacionAgenda(
                        1, 12, hoy.minusDays(1).toString(),
                        3, 4, 75.0),
                new InformeOcupacionAgendas.OcupacionAgenda(
                        2, 14, hoy.toString(),
                        0, 0, null));
    }

    public OcupacionAgendasServiceSimulado(
            List<InformeOcupacionAgendas.OcupacionAgenda> filas) {
        this.filas = List.copyOf(filas);
    }

    @Override
    public InformeOcupacionAgendas consultar(
            Usuario usuario,
            LocalDate desde,
            LocalDate hasta,
            Long medicoId,
            Long agendaId)
            throws SinPermisoException {
        ValidadorOcupacionAgendas.comprobarPermiso(usuario);
        ValidadorOcupacionAgendas.validarPeriodo(desde, hasta);
        ValidadorOcupacionAgendas.validarFiltros(medicoId, agendaId);

        List<InformeOcupacionAgendas.OcupacionAgenda> resultado =
                filas.stream()
                        .filter(fila -> {
                            LocalDate fecha =
                                    LocalDate.parse(fila.fecha());
                            return !fecha.isBefore(desde)
                                    && !fecha.isAfter(hasta);
                        })
                        .filter(fila -> medicoId == null
                                || fila.medicoId() == medicoId)
                        .filter(fila -> agendaId == null
                                || fila.agendaId() == agendaId)
                        .sorted(Comparator
                                .comparing(
                                        (InformeOcupacionAgendas
                                                .OcupacionAgenda fila) ->
                                                fila.fecha())
                                .thenComparingLong(
                                        InformeOcupacionAgendas
                                                .OcupacionAgenda::agendaId))
                        .toList();

        return new InformeOcupacionAgendas(
                desde.toString(), hasta.toString(), resultado);
    }
}
