package permiso;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import rol.RolSistema;

/**
 * CU39 - Cliente. Valida el formato de un cambio de permisos antes de enviarlo.
 * Solo comprueba el formato (D-013); las reglas de negocio las aplica el servidor (D-066).
 */
public final class ValidadorPermisos {

    private ValidadorPermisos() { }

    /** Indica si los permisos del rol se pueden modificar: rol personalizado y activo (D-066). */
    public static boolean modificable(RolSistema rol) {
        return rol != null && !rol.basico() && rol.activo();
    }

    /** Devuelve la lista de errores; vacia si el cambio se puede enviar. */
    public static List<String> validar(RolSistema rol, Set<String> actuales, Set<String> nuevos) {
        List<String> errores = new ArrayList<>();
        if (rol == null) {
            errores.add("Selecciona un rol");
            return errores;
        }
        if (rol.basico()) {
            errores.add("Los permisos de un rol básico no se pueden modificar");
        } else if (!rol.activo()) {
            errores.add("Los permisos de un rol inactivo no se pueden modificar");
        }
        if (nuevos == null) {
            errores.add("Faltan los permisos que se asignan");
        } else if (nuevos.equals(actuales)) {
            errores.add("No has cambiado ningún permiso");
        }
        return errores;
    }
}
