package rol;

/** Validación del formulario de roles (D-013). */
public final class ValidadorRol {

    private ValidadorRol() {
    }

    public static DatosRol validar(
            String nombre, String descripcion) {

        if (nombre == null || nombre.isBlank()) {
            throw new IllegalArgumentException(
                    "El nombre es obligatorio");
        }

        return new DatosRol(
                nombre.trim(),
                descripcion == null ? "" : descripcion.trim());
    }
}