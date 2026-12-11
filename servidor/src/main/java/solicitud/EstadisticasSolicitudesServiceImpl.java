package solicitud;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import paciente.ControlAcceso;
import paciente.DatosInvalidosException;
import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

/** Implementación en memoria de las estadísticas de solicitudes (CU21, D-061). */
public class EstadisticasSolicitudesServiceImpl
        implements EstadisticasSolicitudesService {

    private final SolicitudesRepositorio repositorio;

    public EstadisticasSolicitudesServiceImpl(
            SolicitudesRepositorio repositorio) {
        this.repositorio = repositorio;
    }

    @Override
    public EstadisticasSolicitudes consultar(
            Usuario solicitante,
            LocalDate desde,
            LocalDate hasta)
            throws SinPermisoException, DatosInvalidosException {
        ControlAcceso.exigir(solicitante, Rol.MEDICO);
        exigirIdentidadMedico(solicitante);
        validarFechas(desde, hasta);

        Map<EstadoSolicitud, Long> estados =
                new EnumMap<>(EstadoSolicitud.class);
        Map<Long, Long> tipos = new TreeMap<>();
        Map<Prioridad, Long> prioridades =
                new EnumMap<>(Prioridad.class);
        long total = 0;

        for (SolicitudPrueba solicitud : repositorio.todas()) {
            if (solicitud.getMedicoId() != solicitante.medicoId()
                    || !perteneceAlPeriodo(solicitud, desde, hasta)) {
                continue;
            }

            total++;
            estados.merge(solicitud.getEstado(), 1L, Long::sum);
            tipos.merge(solicitud.getTipoPruebaId(), 1L, Long::sum);
            prioridades.merge(solicitud.getPrioridad(), 1L, Long::sum);
        }

        List<EstadisticasSolicitudes.ConteoEstado> conteosEstado =
                new ArrayList<>();
        estados.forEach((estado, cantidad) ->
                conteosEstado.add(
                        new EstadisticasSolicitudes.ConteoEstado(
                                estado, cantidad)));

        List<EstadisticasSolicitudes.ConteoTipoPrueba> conteosTipo =
                new ArrayList<>();
        tipos.forEach((tipoId, cantidad) ->
                conteosTipo.add(
                        new EstadisticasSolicitudes.ConteoTipoPrueba(
                                tipoId, cantidad)));

        List<EstadisticasSolicitudes.ConteoPrioridad> conteosPrioridad =
                new ArrayList<>();
        prioridades.forEach((prioridad, cantidad) ->
                conteosPrioridad.add(
                        new EstadisticasSolicitudes.ConteoPrioridad(
                                prioridad, cantidad)));

        return new EstadisticasSolicitudes(
                total,
                conteosEstado,
                conteosTipo,
                conteosPrioridad);
    }

    private static void exigirIdentidadMedico(Usuario solicitante)
            throws SinPermisoException {
        if (solicitante.medicoId() == null
                || solicitante.medicoId() <= 0) {
            throw new SinPermisoException(
                    "El identificador del médico es obligatorio");
        }
    }

    private static void validarFechas(
            LocalDate desde,
            LocalDate hasta) throws DatosInvalidosException {
        List<String> errores = new ArrayList<>();
        if ((desde == null) != (hasta == null)) {
            errores.add("Las fechas desde y hasta deben indicarse juntas");
        }
        if (desde != null && hasta != null && desde.isAfter(hasta)) {
            errores.add("La fecha desde no puede ser posterior a hasta");
        }
        if (!errores.isEmpty()) {
            throw new DatosInvalidosException(errores);
        }
    }

    private static boolean perteneceAlPeriodo(
            SolicitudPrueba solicitud,
            LocalDate desde,
            LocalDate hasta) {
        if (desde == null) {
            return true;
        }
        if (solicitud.getFechaSolicitud() == null) {
            return false;
        }
        LocalDate fecha = solicitud.getFechaSolicitud().toLocalDate();
        return !fecha.isBefore(desde) && !fecha.isAfter(hasta);
    }
}
