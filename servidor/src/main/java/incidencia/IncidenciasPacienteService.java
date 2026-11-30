package incidencia;

import cita.CitaNoEncontradaException;
import cita.PacienteNoVinculadoException;
import paciente.SinPermisoException;
import paciente.Usuario;

/**
 * CU07: Servicio para comunicar incidencias
 */

public interface IncidenciasPacienteService {

    IncidenciaPaciente comunicarIncidencia(
            Usuario solicitante,
            DatosIncidenciaPaciente datos)
            throws SinPermisoException,
                   PacienteNoVinculadoException,
                   CitaNoEncontradaException;
}
