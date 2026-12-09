package permiso;

import java.time.LocalDateTime;
import java.util.List;

/**
 * CU39 - Cambio de los permisos de un rol (D-066): permisos anteriores y nuevos,
 * quien lo hizo y cuando (D-017).
 */
public record CambioPermisos(
        long id,
        long rolId,
        List<String> permisosAnteriores,
        List<String> permisosNuevos,
        String realizadoPor,
        LocalDateTime fechaCambio) {

    //Devuelve una copia del cambio con otro id (lo asigna el repositorio)
    public CambioPermisos conId(long nuevoId) {
        return new CambioPermisos(nuevoId, rolId, permisosAnteriores, permisosNuevos, realizadoPor, fechaCambio);
    }
}
