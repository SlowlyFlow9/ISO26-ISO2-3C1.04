package reporte;

import java.util.List;

import paciente.ControlAcceso;
import paciente.Paciente;
import paciente.PacientesRepositorio;
import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

import solicitud.EstadoSolicitud;
import solicitud.SolicitudPrueba;
import solicitud.SolicitudesRepositorio;

import cita.Cita;
import cita.CitasRepositorio;
import cita.EstadoCita;

/** CU43: cálculo de estadísticas globales del sistema. */
public class EstadisticasGlobalesServiceImpl
        implements EstadisticasGlobalesService {

    private final PacientesRepositorio pacientes;
    private final SolicitudesRepositorio solicitudes;
    private final CitasRepositorio citas;

    public EstadisticasGlobalesServiceImpl(
            PacientesRepositorio pacientes,
            SolicitudesRepositorio solicitudes,
            CitasRepositorio citas) {

        this.pacientes = pacientes;
        this.solicitudes = solicitudes;
        this.citas = citas;
    }

    @Override
    public EstadisticasGlobales generarEstadisticasGlobales(
            Usuario usuario) throws SinPermisoException {

        ControlAcceso.exigir(usuario, Rol.ADMINISTRADOR);

        List<Paciente> listaPacientes = pacientes.todos();
        List<SolicitudPrueba> listaSolicitudes = solicitudes.todas();
        List<Cita> listaCitas = citas.todas();

        long pacientesActivos = listaPacientes.stream()
                .filter(Paciente::isActivo)
                .count();

        long pacientesInactivos =
                listaPacientes.size() - pacientesActivos;

        return new EstadisticasGlobales(
                listaPacientes.size(),
                pacientesActivos,
                pacientesInactivos,

                listaSolicitudes.size(),
                contarSolicitudes(listaSolicitudes,
                        EstadoSolicitud.PENDIENTE_CITACION),
                contarSolicitudes(listaSolicitudes,
                        EstadoSolicitud.CITADA),
                contarSolicitudes(listaSolicitudes,
                        EstadoSolicitud.REALIZADA),
                contarSolicitudes(listaSolicitudes,
                        EstadoSolicitud.ANULADA),

                listaCitas.size(),
                contarCitas(listaCitas, EstadoCita.PROGRAMADA),
                contarCitas(listaCitas, EstadoCita.CONFIRMADA),
                contarCitas(listaCitas, EstadoCita.CANCELADA),
                contarCitas(listaCitas, EstadoCita.REALIZADA));
    }

    private long contarSolicitudes(
            List<SolicitudPrueba> solicitudes,
            EstadoSolicitud estado) {

        return solicitudes.stream()
                .filter(solicitud -> solicitud.getEstado() == estado)
                .count();
    }

    private long contarCitas(
            List<Cita> citas,
            EstadoCita estado) {

        return citas.stream()
                .filter(cita -> cita.getEstado() == estado)
                .count();
    }
}