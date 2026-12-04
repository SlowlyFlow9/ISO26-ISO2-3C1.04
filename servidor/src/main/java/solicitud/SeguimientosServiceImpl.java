package solicitud;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import cita.Cita;
import cita.CitasService;
import cita.EstadoCita;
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
    private final CitasService citasService;

    public SeguimientosServiceImpl(
            SolicitudesRepositorio solicitudes,
            IdentidadPaciente identidadPaciente,
            CitasService citasService) {

        if (solicitudes == null || identidadPaciente == null
                || citasService == null) {
            throw new IllegalArgumentException(
                    "Las dependencias son obligatorias");
        }

        this.solicitudes = solicitudes;
        this.identidadPaciente = identidadPaciente;
        this.citasService = citasService;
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

    @Override
    public List<RevisionPeriodica> listarMisRevisiones(Usuario solicitante)
            throws SinPermisoException,
                   PacienteNoVinculadoException {

        List<SolicitudPrueba> seguimientos = listarMisSeguimientos(solicitante);

        //CU01 ya comprueba que las citas son del paciente
        List<Cita> citas = citasService.listarMisCitas(solicitante);

        List<RevisionPeriodica> revisiones = new ArrayList<>();

        for (SolicitudPrueba s : seguimientos) {

            Optional<Cita> cita = citas.stream()
                    .filter(c -> Long.valueOf(s.getId()).equals(c.getSolicitudId()))
                    .filter(c -> c.getEstado() != EstadoCita.CANCELADA)
                    .filter(c -> c.getFechaHora() != null)
                    .min(Comparator.comparing(Cita::getFechaHora));

            LocalDateTime inicio = cita.map(Cita::getFechaHora).orElse(null);

            for (int k = 1; k <= s.getNumeroRepeticiones(); k++) {

                RevisionPeriodica.Estado estado;

                if (k > 1) {
                    estado = RevisionPeriodica.Estado.PREVISTA;
                } else if (cita.isEmpty()) {
                    estado = RevisionPeriodica.Estado.PENDIENTE_CITA;
                } else if (cita.get().getEstado() == EstadoCita.REALIZADA) {
                    estado = RevisionPeriodica.Estado.REALIZADA;
                } else {
                    estado = RevisionPeriodica.Estado.CITADA;
                }

                revisiones.add(new RevisionPeriodica(
                        s.getId(),
                        s.getTipoPruebaId(),
                        k,
                        s.getNumeroRepeticiones(),
                        inicio == null ? null : sumar(inicio, (k - 1) * s.getIntervalo(), s.getUnidad()),
                        k == 1 ? cita.map(Cita::getId).orElse(null) : null,
                        estado));
            }
        }

        return revisiones;
    }

    private static LocalDateTime sumar(
            LocalDateTime fecha, int cantidad, UnidadPeriodicidad unidad) {

        return switch (unidad) {
            case DIAS -> fecha.plusDays(cantidad);
            case SEMANAS -> fecha.plusWeeks(cantidad);
            case MESES -> fecha.plusMonths(cantidad);
        };
    }
}
