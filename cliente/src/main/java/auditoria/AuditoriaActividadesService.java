package auditoria;

import java.util.List;

import paciente.Usuario;

/**
 * CU40 - Cliente. Consulta del registro de actividades de los usuarios (D-067).
 * Solo la puede usar el rol Administrador del Sistema.
 *
 * Errores: IllegalArgumentException (filtros no validos), SecurityException (sin permiso)
 * y ServicioNoDisponibleException (fallo de comunicacion).
 */
public interface AuditoriaActividadesService {

    //Actividades que cumplen el filtro, de la mas reciente a la mas antigua
    List<ActividadUsuario> consultar(
            Usuario solicitante,
            FiltroActividades filtro);
}
