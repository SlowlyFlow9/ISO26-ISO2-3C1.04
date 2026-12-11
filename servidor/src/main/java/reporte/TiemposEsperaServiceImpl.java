package reporte;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import cita.Cita;
import cita.CitasRepositorio;
import cita.EstadoCita;
import paciente.ControlAcceso;
import paciente.DatosInvalidosException;
import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;
import solicitud.EstadoSolicitud;
import solicitud.Prioridad;
import solicitud.SolicitudPrueba;
import solicitud.SolicitudesRepositorio;

/** Implementación en memoria de los informes de espera (CU31, D-063). */
public class TiemposEsperaServiceImpl implements TiemposEsperaService {

    private static final BigDecimal NANOS_POR_DIA =
            new BigDecimal("86400000000000");

    private final SolicitudesRepositorio solicitudes;
    private final CitasRepositorio citas;

    public TiemposEsperaServiceImpl(
            SolicitudesRepositorio solicitudes,
            CitasRepositorio citas) {
        this.solicitudes = solicitudes;
        this.citas = citas;
    }

    @Override
    public InformeTiemposEspera generar(
            Usuario solicitante,
            LocalDate desde,
            LocalDate hasta,
            Long tipoPruebaId,
            Prioridad prioridad)
            throws SinPermisoException, DatosInvalidosException {
        ControlAcceso.exigir(
                solicitante, Rol.PERSONAL_ADMINISTRATIVO);
        validar(desde, hasta, tipoPruebaId);

        LocalDateTime finPeriodo = hasta.atTime(LocalTime.MAX);
        Map<ClaveGrupo, Acumulador> acumulados = new HashMap<>();

        for (SolicitudPrueba solicitud : solicitudes.todas()) {
            if (!esIncluible(solicitud, desde, hasta,
                    tipoPruebaId, prioridad)) {
                continue;
            }

            ClaveGrupo clave = new ClaveGrupo(
                    solicitud.getTipoPruebaId(),
                    solicitud.getPrioridad());
            Acumulador acumulador = acumulados.computeIfAbsent(
                    clave, ignorada -> new Acumulador());

            LocalDateTime fechaCita = primeraCitaDelPeriodo(
                    solicitud.getId(), finPeriodo);
            if (fechaCita == null) {
                acumulador.agregarPendiente(
                        diasEntre(solicitud.getFechaSolicitud(), finPeriodo));
            } else {
                acumulador.agregarConCita(
                        diasEntre(solicitud.getFechaSolicitud(), fechaCita));
            }
        }

        List<InformeTiemposEspera.GrupoTiemposEspera> grupos =
                acumulados.entrySet().stream()
                        .sorted(Map.Entry.comparingByKey(
                                Comparator.comparingLong(
                                                ClaveGrupo::tipoPruebaId)
                                        .thenComparing(
                                                ClaveGrupo::prioridad)))
                        .map(entrada -> entrada.getValue().crearGrupo(
                                entrada.getKey()))
                        .toList();

        return new InformeTiemposEspera(
                desde.toString(),
                hasta.toString(),
                grupos);
    }

    private LocalDateTime primeraCitaDelPeriodo(
            long solicitudId,
            LocalDateTime finPeriodo) {
        return citas.listarPorSolicitud(solicitudId).stream()
                .filter(TiemposEsperaServiceImpl
                        ::cuentaComoCitaNoCancelada)
                .map(Cita::getFechaHora)
                .filter(fecha -> fecha != null
                        && !fecha.isAfter(finPeriodo))
                .min(Comparator.naturalOrder())
                .orElse(null);
    }

    private static boolean cuentaComoCitaNoCancelada(Cita cita) {
        EstadoCita estado = cita.getEstado();
        return estado == EstadoCita.PROGRAMADA
                || estado == EstadoCita.CONFIRMADA
                || estado == EstadoCita.REALIZADA;
    }

    private static boolean esIncluible(
            SolicitudPrueba solicitud,
            LocalDate desde,
            LocalDate hasta,
            Long tipoPruebaId,
            Prioridad prioridad) {
        if (solicitud.getFechaSolicitud() == null
                || solicitud.getEstado() == null
                || solicitud.getPrioridad() == null
                || solicitud.getEstado() == EstadoSolicitud.ANULADA) {
            return false;
        }

        LocalDate fecha = solicitud.getFechaSolicitud().toLocalDate();
        return !fecha.isBefore(desde)
                && !fecha.isAfter(hasta)
                && (tipoPruebaId == null
                        || tipoPruebaId == solicitud.getTipoPruebaId())
                && (prioridad == null
                        || prioridad == solicitud.getPrioridad());
    }

    private static BigDecimal diasEntre(
            LocalDateTime inicio,
            LocalDateTime fin) {
        Duration duracion = Duration.between(inicio, fin);
        if (duracion.isNegative()) {
            throw new IllegalStateException(
                    "La fecha de espera final es anterior a la solicitud");
        }

        BigDecimal nanos = BigDecimal.valueOf(duracion.getSeconds())
                .multiply(BigDecimal.valueOf(1_000_000_000L))
                .add(BigDecimal.valueOf(duracion.getNano()));
        return nanos.divide(NANOS_POR_DIA, 12, RoundingMode.HALF_UP);
    }

    private static void validar(
            LocalDate desde,
            LocalDate hasta,
            Long tipoPruebaId)
            throws DatosInvalidosException {
        List<String> errores = new ArrayList<>();

        if (desde == null || hasta == null) {
            errores.add("Las dos fechas son obligatorias");
        } else if (desde.isAfter(hasta)) {
            errores.add(
                    "La fecha inicial no puede ser posterior a la final");
        }
        if (tipoPruebaId != null && tipoPruebaId <= 0) {
            errores.add(
                    "El identificador del tipo de prueba debe ser positivo");
        }

        if (!errores.isEmpty()) {
            throw new DatosInvalidosException(errores);
        }
    }

    private record ClaveGrupo(
            long tipoPruebaId,
            Prioridad prioridad) {
    }

    private static final class Acumulador {
        private long solicitudesConCita;
        private BigDecimal totalDiasConCita = BigDecimal.ZERO;
        private long solicitudesPendientes;
        private BigDecimal totalDiasPendientes = BigDecimal.ZERO;

        private void agregarConCita(BigDecimal dias) {
            solicitudesConCita++;
            totalDiasConCita = totalDiasConCita.add(dias);
        }

        private void agregarPendiente(BigDecimal dias) {
            solicitudesPendientes++;
            totalDiasPendientes = totalDiasPendientes.add(dias);
        }

        private InformeTiemposEspera.GrupoTiemposEspera crearGrupo(
                ClaveGrupo clave) {
            return new InformeTiemposEspera.GrupoTiemposEspera(
                    clave.tipoPruebaId(),
                    clave.prioridad(),
                    solicitudesConCita,
                    media(solicitudesConCita, totalDiasConCita),
                    solicitudesPendientes,
                    media(solicitudesPendientes, totalDiasPendientes));
        }

        private static Double media(
                long cantidad,
                BigDecimal total) {
            if (cantidad == 0) {
                return null;
            }
            return total.divide(
                    BigDecimal.valueOf(cantidad),
                    2,
                    RoundingMode.HALF_UP).doubleValue();
        }
    }
}
