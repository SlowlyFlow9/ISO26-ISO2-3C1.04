package reporte;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import agenda.AgendaMedica;
import agenda.AgendasRepositorio;
import agenda.HuecoAgenda;
import agenda.HuecosAgendaRepositorio;
import cita.CitasRepositorio;
import cita.EstadoCita;
import paciente.ControlAcceso;
import paciente.DatosInvalidosException;
import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

/** CU30: implementación del informe de ocupación (D-062). */
public class OcupacionAgendasServiceImpl
        implements OcupacionAgendasService {

    private final AgendasRepositorio agendas;
    private final HuecosAgendaRepositorio huecos;
    private final CitasRepositorio citas;

    public OcupacionAgendasServiceImpl(
            AgendasRepositorio agendas,
            HuecosAgendaRepositorio huecos,
            CitasRepositorio citas) {
        this.agendas = agendas;
        this.huecos = huecos;
        this.citas = citas;
    }

    @Override
    public InformeOcupacionAgendas generar(
            Usuario solicitante,
            LocalDate desde,
            LocalDate hasta,
            Long medicoId,
            Long agendaId)
            throws SinPermisoException, DatosInvalidosException {
        ControlAcceso.exigir(
                solicitante, Rol.PERSONAL_ADMINISTRATIVO);

        validar(desde, hasta, medicoId, agendaId);

        List<InformeOcupacionAgendas.OcupacionAgenda> filas =
                new ArrayList<>();

        agendas.listar(medicoId, null, null).stream()
                .filter(agenda -> dentroDelPeriodo(
                        agenda, desde, hasta))
                .filter(agenda -> agendaId == null
                        || agendaId.equals(agenda.getId()))
                .sorted(Comparator
                        .comparing(AgendaMedica::getFecha)
                        .thenComparingLong(agenda ->
                                agenda.getId()))
                .forEach(agenda ->
                        filas.add(calcularOcupacion(agenda)));

        return new InformeOcupacionAgendas(
                desde.toString(),
                hasta.toString(),
                filas);
    }

    private InformeOcupacionAgendas.OcupacionAgenda calcularOcupacion(
            AgendaMedica agenda) {
        List<HuecoAgenda> disponibles = huecos
                .listarPorAgenda(agenda.getId())
                .stream()
                .filter(hueco -> !hueco.isBloqueado())
                .toList();

        long ocupados = disponibles.stream()
                .filter(hueco -> citas
                        .listarPorHueco(hueco.getId())
                        .stream()
                        .anyMatch(OcupacionAgendasServiceImpl
                                ::cuentaComoOcupada))
                .count();

        long capacidad = disponibles.size();
        Double porcentaje = capacidad == 0
                ? null
                : 100.0 * ocupados / capacidad;

        return new InformeOcupacionAgendas.OcupacionAgenda(
                agenda.getId(),
                agenda.getMedicoId(),
                agenda.getFecha().toString(),
                ocupados,
                capacidad,
                porcentaje);
    }

    private static boolean cuentaComoOcupada(
            cita.Cita cita) {
        return cita.getEstado() == EstadoCita.PROGRAMADA
                || cita.getEstado() == EstadoCita.CONFIRMADA
                || cita.getEstado() == EstadoCita.REALIZADA;
    }

    private static boolean dentroDelPeriodo(
            AgendaMedica agenda,
            LocalDate desde,
            LocalDate hasta) {
        LocalDate fecha = agenda.getFecha();
        return fecha != null
                && !fecha.isBefore(desde)
                && !fecha.isAfter(hasta);
    }

    private static void validar(
            LocalDate desde,
            LocalDate hasta,
            Long medicoId,
            Long agendaId)
            throws DatosInvalidosException {
        List<String> errores = new ArrayList<>();

        if (desde == null || hasta == null) {
            errores.add("Las dos fechas son obligatorias");
        } else if (desde.isAfter(hasta)) {
            errores.add(
                    "La fecha inicial no puede ser posterior a la final");
        }

        if (medicoId != null && medicoId <= 0) {
            errores.add("El identificador del médico debe ser positivo");
        }

        if (agendaId != null && agendaId <= 0) {
            errores.add("El identificador de la agenda debe ser positivo");
        }

        if (!errores.isEmpty()) {
            throw new DatosInvalidosException(errores);
        }
    }
}
