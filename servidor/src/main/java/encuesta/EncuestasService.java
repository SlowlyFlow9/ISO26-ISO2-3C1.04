package encuesta;

import java.util.List;

import cita.Cita;
import cita.CitaNoEncontradaException;
import cita.PacienteNoVinculadoException;
import paciente.SinPermisoException;
import paciente.Usuario;

/**
 * CU08: hacer encuesta de satisfacción.
 */
public interface EncuestasService {

    /** Pruebas realizadas del paciente que aún no tienen encuesta. */
    List<Cita> listarPendientes(Usuario solicitante)
            throws SinPermisoException,
                   PacienteNoVinculadoException;

    /** Registra la encuesta de una cita realizada del paciente. */
    EncuestaSatisfaccion responder(Usuario solicitante, DatosEncuesta datos)
            throws SinPermisoException,
                   PacienteNoVinculadoException,
                   CitaNoEncontradaException,
                   CitaNoValorableException;
}
