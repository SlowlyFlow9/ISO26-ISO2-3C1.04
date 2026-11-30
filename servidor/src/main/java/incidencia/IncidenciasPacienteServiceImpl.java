package incidencia;

import java.time.LocalDateTime;

import cita.CitaNoEncontradaException;
import cita.CitasService;
import cita.IdentidadPaciente;
import cita.PacienteNoVinculadoException;
import paciente.ControlAcceso;
import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

/**
 * CU07: Implementacion del registro de incidencias
 */

public class IncidenciasPacienteServiceImpl
        implements IncidenciasPacienteService {

    private final IncidenciasPacienteRepositorio repositorio;
    private final IdentidadPaciente identidadPaciente;
    private final CitasService citasService;

    public IncidenciasPacienteServiceImpl(
            IncidenciasPacienteRepositorio repositorio,
            IdentidadPaciente identidadPaciente,
            CitasService citasService) {

        if (repositorio == null
                || identidadPaciente == null
                || citasService == null) {

            throw new IllegalArgumentException(
                    "Las dependencias son obligatorias");
        }

        this.repositorio = repositorio;
        this.identidadPaciente = identidadPaciente;
        this.citasService = citasService;
    }

    @Override
    public IncidenciaPaciente comunicarIncidencia(
            Usuario solicitante,
            DatosIncidenciaPaciente datos)
            throws SinPermisoException,
                   PacienteNoVinculadoException,
                   CitaNoEncontradaException {

        //comprobar que el usuario es un paciente
        ControlAcceso.exigir(solicitante, Rol.PACIENTE);

        //obtener la identidad del paciente
        long pacienteId =
                identidadPaciente.obtenerPacienteId(
                        solicitante);

        //validar la descripcion
        if (datos == null
                || datos.descripcion() == null
                || datos.descripcion().isBlank()) {

            throw new IllegalArgumentException(
                    "La descripcion es obligatoria");
        }

        String descripcion = datos.descripcion().trim();
        Long citaId = datos.citaId();

        //si indica una cita, debe ser suya
        if (citaId != null) {

            if (citaId <= 0) {
                throw new IllegalArgumentException(
                        "El identificador de cita debe ser positivo");
            }

            citasService.consultarMiCita(
                    solicitante, citaId);
        }

        //crear y guardar la incidencia
        IncidenciaPaciente incidencia =
                new IncidenciaPaciente(
                        null,
                        pacienteId,
                        descripcion,
                        LocalDateTime.now(),
                        citaId);

        return repositorio.guardar(incidencia);
    }
}
