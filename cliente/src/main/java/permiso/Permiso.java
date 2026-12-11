package permiso;

/**
 * CU39 - Cliente. Permiso del catalogo fijo del sistema (D-066), tal como lo devuelve GET /permisos.
 * Cada permiso corresponde a una operacion protegida.
 */
public record Permiso(
        String codigo,
        String nombre,
        String descripcion) {

    //En las listas y casillas se muestra el nombre
    @Override
    public String toString() {
        return nombre;
    }
}
