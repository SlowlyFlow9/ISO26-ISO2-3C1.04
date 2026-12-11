package solicitud;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import cita.Cita;
import cita.CitasRepositorio;
import cita.EstadoCita;

/**
 * CU50: genera solicitudes pendientes para las revisiones periodicas vencidas.
 */
public class NecesidadesCitasServiceImpl implements NecesidadesCitasService {

    private final SolicitudesRepositorio solicitudes;
    private final CitasRepositorio citas;

    public NecesidadesCitasServiceImpl(
            SolicitudesRepositorio solicitudes,
            CitasRepositorio citas) {

        if (solicitudes == null || citas == null) {
            throw new IllegalArgumentException(
                    "Las dependencias son obligatorias");
        }

        this.solicitudes = solicitudes;
        this.citas = citas;
    }

    @Override
    public synchronized List<NecesidadCitaPeriodica> generarNecesidadesCitas(
            LocalDateTime ahora) {

        if (ahora == null) {
            throw new IllegalArgumentException(
                    "La fecha actual es obligatoria");
        }

        List<NecesidadCitaPeriodica> generadas = new ArrayList<>();

        for (SolicitudPrueba seguimiento : solicitudes.todas()) {
            if (!seguimiento.esSeguimiento()
                    || seguimiento.getEstado() == EstadoSolicitud.ANULADA) {
                continue;
            }

            List<Cita> citasSeguimiento = citas.listarPorSolicitud(
                    seguimiento.getId()).stream()
                    .filter(CitasRepositorioConEstado::noCancelada)
                    .sorted(Comparator.comparing(Cita::getFechaHora,
                            Comparator.nullsLast(Comparator.naturalOrder())))
                    .toList();

            if (citasSeguimiento.isEmpty()
                    || citasSeguimiento.get(0).getFechaHora() == null) {
                continue;
            }

            LocalDateTime fechaAnterior =
                    citasSeguimiento.get(0).getFechaHora();
            int repeticion = 2;
            boolean derivadaPendiente = false;

            List<SolicitudPrueba> derivadas = solicitudes.todas().stream()
                    .filter(s -> seguimiento.getId()
                            == (s.getSolicitudOrigenId() == null
                                    ? -1L : s.getSolicitudOrigenId()))
                    .sorted(Comparator.comparing(SolicitudPrueba::getId))
                    .toList();

            for (SolicitudPrueba derivada : derivadas) {
                // Una anulada consume su repeticion: no se recrea ni detiene la serie.
                if (derivada.getEstado() == EstadoSolicitud.ANULADA) {
                    fechaAnterior = sumar(
                            fechaAnterior,
                            seguimiento.getIntervalo(),
                            seguimiento.getUnidad());
                    repeticion++;
                    continue;
                }

                List<Cita> citasDerivada = citas.listarPorSolicitud(
                        derivada.getId()).stream()
                        .filter(CitasRepositorioConEstado::noCancelada)
                        .sorted(Comparator.comparing(Cita::getFechaHora,
                                Comparator.nullsLast(Comparator.naturalOrder())))
                        .toList();

                if (citasDerivada.isEmpty()
                        || citasDerivada.get(0).getFechaHora() == null) {
                    derivadaPendiente = true;
                    break;
                }

                fechaAnterior = citasDerivada.get(0).getFechaHora();
                repeticion++;
            }

            if (derivadaPendiente) {
                continue;
            }

            if (repeticion > seguimiento.getNumeroRepeticiones()) {
                continue;
            }

            LocalDateTime fechaNecesidad = sumar(
                    fechaAnterior,
                    seguimiento.getIntervalo(),
                    seguimiento.getUnidad());

            if (fechaNecesidad.isAfter(ahora)) {
                continue;
            }

            SolicitudPrueba generada = solicitudes.guardar(
                    new SolicitudPrueba(
                            0,
                            seguimiento.getPacienteId(),
                            seguimiento.getMedicoId(),
                            seguimiento.getTipoPruebaId(),
                            seguimiento.getIndicacionClinica(),
                            seguimiento.getJustificacion(),
                            seguimiento.getPrioridad(),
                            ahora,
                            EstadoSolicitud.PENDIENTE_CITACION,
                            null,
                            null,
                            null,
                            seguimiento.getId()));

            generadas.add(new NecesidadCitaPeriodica(
                    seguimiento.getId(),
                    generada.getId(),
                    generada.getPacienteId(),
                    generada.getTipoPruebaId(),
                    fechaNecesidad));
        }

        return List.copyOf(generadas);
    }

    private static LocalDateTime sumar(
            LocalDateTime fecha,
            int cantidad,
            UnidadPeriodicidad unidad) {

        return switch (unidad) {
            case DIAS -> fecha.plusDays(cantidad);
            case SEMANAS -> fecha.plusWeeks(cantidad);
            case MESES -> fecha.plusMonths(cantidad);
        };
    }

    private static final class CitasRepositorioConEstado {
        private static boolean noCancelada(Cita cita) {
            return cita.getEstado() != EstadoCita.CANCELADA;
        }
    }
}
