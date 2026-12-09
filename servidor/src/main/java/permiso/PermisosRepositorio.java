package permiso;

import java.util.List;

/**
 * CU39 - Almacenamiento de los permisos asignados a los roles personalizados y de su historial (D-066).
 */
public interface PermisosRepositorio {

    //Codigos de los permisos asignados a un rol; lista vacia si no tiene
    List<String> permisosDe(long rolId);

    //Sustituye los permisos de un rol
    void guardar(long rolId, List<String> permisos);

    //Guarda un cambio; si su id es 0 se le asigna uno nuevo
    CambioPermisos guardarCambio(CambioPermisos cambio);

    //Cambios de un rol, del mas reciente al mas antiguo
    List<CambioPermisos> historial(long rolId);
}
