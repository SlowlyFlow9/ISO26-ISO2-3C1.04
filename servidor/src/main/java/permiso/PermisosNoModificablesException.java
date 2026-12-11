package permiso;

/**
 * CU39: los permisos del rol no se pueden modificar porque es un rol basico o esta inactivo (D-066).
 * El servidor HTTP la traduce a 409.
 */
public class PermisosNoModificablesException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public PermisosNoModificablesException(String mensaje) {
        super(mensaje);
    }
}
