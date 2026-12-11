package rol;

import java.time.LocalDateTime;

/** Modelo de rol recibido del servidor (CU38). */
public record RolSistema(
        long id,
        String nombre,
        String descripcion,
        boolean activo,
        boolean basico,
        String modificadoPor,
        LocalDateTime fechaModificacion) {
}