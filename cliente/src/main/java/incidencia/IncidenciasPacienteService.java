package incidencia;

import cita.CitaNoEncontradaException;
import paciente.SinPermisoException;
import paciente.Usuario;

/**
 * CU07: contrato del servicio del cliente
 */
public interface IncidenciasPacienteService {

    IncidenciaPaciente comunicarIncidencia(
            Usuario usuario,
            DatosIncidenciaPaciente datos)
            throws SinPermisoException,
                   CitaNoEncontradaException;
}
