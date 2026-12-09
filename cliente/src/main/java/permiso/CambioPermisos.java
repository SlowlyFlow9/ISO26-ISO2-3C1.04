package permiso;

import java.time.LocalDateTime;
import java.util.List;

/**
 * CU39 - Cliente. Cambio de los permisos de un rol, tal como lo devuelve el historial (D-066):
 * permisos anteriores y nuevos, quien lo hizo y cuando (D-017).
 */
public record CambioPermisos(
        long id,
        long rolId,
        List<String> permisosAnteriores,
        List<String> permisosNuevos,
        String realizadoPor,
        LocalDateTime fechaCambio) {
}
