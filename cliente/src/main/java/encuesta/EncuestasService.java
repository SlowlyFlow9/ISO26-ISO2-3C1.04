package encuesta;

import java.util.List;

import cita.Cita;
import cita.CitaNoEncontradaException;
import cita.PacienteNoVinculadoException;
import paciente.SinPermisoException;
import paciente.Usuario;

/**
 * CU08: Encuestas de satisfacción del paciente.
 */

public interface EncuestasService {

    List<Cita> listarPendientes(Usuario usuario)
            throws SinPermisoException,
                   PacienteNoVinculadoException;

    EncuestaSatisfaccion responder(
            Usuario usuario,
            DatosEncuesta datos)
            throws SinPermisoException,
                   PacienteNoVinculadoException,
                   CitaNoEncontradaException,
                   CitaNoValorableException;
}
