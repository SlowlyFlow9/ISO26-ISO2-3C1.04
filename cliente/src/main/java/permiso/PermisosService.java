package permiso;

import java.util.List;

import paciente.Usuario;

/**
 * CU39 - Cliente. Operaciones de la gestion de permisos que consume la interfaz (D-066).
 * Solo las puede usar el rol Administrador del Sistema.
 *
 * Errores: IllegalArgumentException (permisos no validos o sin cambios), SecurityException (sin permiso),
 * NoSuchElementException (rol inexistente), IllegalStateException (rol basico o inactivo)
 * y ServicioNoDisponibleException (fallo de comunicacion).
 */
public interface PermisosService {

    //Catalogo de permisos del sistema
    List<Permiso> consultarCatalogo(
            Usuario solicitante);

    //Codigos de los permisos asignados a un rol
    List<String> consultarPermisosDeRol(
            Usuario solicitante,
            long rolId);

    //Sustituye los permisos de un rol y devuelve los que quedan asignados
    List<String> asignarPermisos(
            Usuario solicitante,
            long rolId,
            DatosPermisos datos);

    //Cambios de permisos de un rol, del mas reciente al mas antiguo
    List<CambioPermisos> consultarHistorial(
            Usuario solicitante,
            long rolId);
}
