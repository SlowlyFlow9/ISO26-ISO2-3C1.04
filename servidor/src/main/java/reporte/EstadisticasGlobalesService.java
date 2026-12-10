package reporte;

import paciente.SinPermisoException;
import paciente.Usuario;

/** CU43: servicio de estadísticas globales. */
public interface EstadisticasGlobalesService {

    EstadisticasGlobales generarEstadisticasGlobales(
            Usuario usuario) throws SinPermisoException;
}