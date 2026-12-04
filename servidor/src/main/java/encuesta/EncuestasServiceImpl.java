package encuesta;

import java.time.LocalDateTime;
import java.util.List;

import cita.Cita;
import cita.CitaNoEncontradaException;
import cita.CitasService;
import cita.EstadoCita;
import cita.IdentidadPaciente;
import cita.PacienteNoVinculadoException;
import paciente.ControlAcceso;
import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

/**
 * CU08: implementación de las encuestas de satisfacción (D-055).
 */
public class EncuestasServiceImpl implements EncuestasService {

    public static final int PUNTUACION_MINIMA = 1;
    public static final int PUNTUACION_MAXIMA = 5;
    public static final int LONGITUD_MAXIMA_COMENTARIO = 500;

    private final EncuestasRepositorio repositorio;
    private final IdentidadPaciente identidadPaciente;
    private final CitasService citasService;

    public EncuestasServiceImpl(
            EncuestasRepositorio repositorio,
            IdentidadPaciente identidadPaciente,
            CitasService citasService) {

        if (repositorio == null || identidadPaciente == null || citasService == null) {
            throw new IllegalArgumentException("Las dependencias son obligatorias");
        }

        this.repositorio = repositorio;
        this.identidadPaciente = identidadPaciente;
        this.citasService = citasService;
    }

    @Override
    public List<Cita> listarPendientes(Usuario solicitante)
            throws SinPermisoException,
                   PacienteNoVinculadoException {

        ControlAcceso.exigir(solicitante, Rol.PACIENTE);

        // CU01 ya devuelve solo las citas del paciente
        return citasService.listarMisCitas(solicitante).stream()
                .filter(cita -> cita.getEstado() == EstadoCita.REALIZADA)
                .filter(cita -> !repositorio.existePorCita(cita.getId()))
                .map(Cita::copia)
                .toList();
    }

    // synchronized: la comprobación de encuesta previa y el guardado no deben intercalarse
    @Override
    public synchronized EncuestaSatisfaccion responder(Usuario solicitante, DatosEncuesta datos)
            throws SinPermisoException,
                   PacienteNoVinculadoException,
                   CitaNoEncontradaException,
                   CitaNoValorableException {

        ControlAcceso.exigir(solicitante, Rol.PACIENTE);

        long pacienteId = identidadPaciente.obtenerPacienteId(solicitante);

        if (datos == null) {
            throw new IllegalArgumentException("Los datos de la encuesta son obligatorios");
        }

        if (datos.citaId() == null || datos.citaId() <= 0) {
            throw new IllegalArgumentException("El identificador de cita debe ser positivo");
        }

        if (datos.puntuacion() == null
                || datos.puntuacion() < PUNTUACION_MINIMA
                || datos.puntuacion() > PUNTUACION_MAXIMA) {
            throw new IllegalArgumentException("La puntuación debe estar entre 1 y 5");
        }

        String comentario = normalizarComentario(datos.comentario());

        // CU01 comprueba que la cita existe y es del paciente
        Cita cita = citasService.consultarMiCita(solicitante, datos.citaId());

        if (cita.getEstado() != EstadoCita.REALIZADA) {
            throw new CitaNoValorableException("Solo se pueden valorar pruebas realizadas");
        }

        if (repositorio.existePorCita(cita.getId())) {
            throw new CitaNoValorableException("La prueba ya tiene una encuesta");
        }

        return repositorio.guardar(new EncuestaSatisfaccion(
                null,
                pacienteId,
                cita.getId(),
                datos.puntuacion(),
                comentario,
                LocalDateTime.now()));
    }

    private static String normalizarComentario(String comentario) {

        if (comentario == null || comentario.isBlank()) {
            return null;
        }

        String limpio = comentario.trim();

        if (limpio.length() > LONGITUD_MAXIMA_COMENTARIO) {
            throw new IllegalArgumentException(
                    "El comentario no puede superar los 500 caracteres");
        }

        return limpio;
    }
}
