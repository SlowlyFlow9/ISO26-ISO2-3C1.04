package rol;

import java.time.LocalDateTime;

/** CU38: rol configurable del sistema (D-053). */
public record RolSistema(
        long id,
        String nombre,
        String descripcion,
        boolean activo,
        boolean basico,
        String modificadoPor,
        LocalDateTime fechaModificacion) {

    public RolSistema conId(long nuevoId) {
        return new RolSistema(
                nuevoId, nombre, descripcion,
                activo, basico, modificadoPor,
                fechaModificacion);
    }

    public RolSistema conDatos(String nombre,
            String descripcion, String usuario,
            LocalDateTime fecha) {

        return new RolSistema(
                id, nombre, descripcion,
                activo, basico, usuario, fecha);
    }

    public RolSistema desactivado(String usuario,
            LocalDateTime fecha) {

        return new RolSistema(
                id, nombre, descripcion,
                false, basico, usuario, fecha);
    }
}