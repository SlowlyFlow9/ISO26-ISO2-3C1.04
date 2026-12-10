package reporte;

import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

/** Validaciones del cliente del CU43. */
public final class ValidadorEstadisticasGlobales {

    private ValidadorEstadisticasGlobales() {
    }

    public static void comprobarPermiso(Usuario usuario)
            throws SinPermisoException {

        if (usuario == null
                || usuario.nombre() == null
                || usuario.nombre().isBlank()
                || usuario.rol() != Rol.ADMINISTRADOR) {

            throw new SinPermisoException(
                    "Solo el administrador puede consultar "
                            + "las estadísticas globales");
        }
    }
}