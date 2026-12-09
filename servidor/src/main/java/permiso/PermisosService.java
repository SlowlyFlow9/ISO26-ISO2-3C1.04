package permiso;

import java.util.List;

import paciente.SinPermisoException;
import paciente.Usuario;

/**
 * CU39 - Operaciones de la gestion de permisos (D-066). Solo las puede usar el rol Administrador.
 *
 * Errores: SinPermisoException (sin rol Administrador), IllegalArgumentException (permisos o
 * identificador no validos, o sin cambios), NoSuchElementException (rol inexistente) y
 * PermisosNoModificablesException (rol basico o inactivo).
 */
public interface PermisosService {

    //Catalogo de permisos del sistema
    List<Permiso> consultarCatalogo(
            Usuario solicitante) throws SinPermisoException;

    //Codigos de los permisos de un rol: los fijos de un rol basico o los asignados a uno personalizado
    List<String> consultarPermisosDeRol(
            Usuario solicitante,
            long rolId) throws SinPermisoException;

    //Sustituye los permisos de un rol personalizado activo y devuelve los que quedan asignados
    List<String> asignarPermisos(
            Usuario solicitante,
            long rolId,
            DatosPermisos datos) throws SinPermisoException;

    //Cambios de permisos de un rol, del mas reciente al mas antiguo
    List<CambioPermisos> consultarHistorial(
            Usuario solicitante,
            long rolId) throws SinPermisoException;
}
