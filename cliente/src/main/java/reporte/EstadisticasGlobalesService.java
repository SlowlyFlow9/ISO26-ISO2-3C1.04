package reporte;

import paciente.SinPermisoException;
import paciente.Usuario;

/** Servicio de consulta de estadísticas globales (CU43). */
public interface EstadisticasGlobalesService {

    EstadisticasGlobales generarEstadisticasGlobales(
            Usuario usuario) throws SinPermisoException;
}