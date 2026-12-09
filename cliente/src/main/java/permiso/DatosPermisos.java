package permiso;

import java.util.List;

/**
 * CU39 - Cliente. Permisos que se asignan a un rol (cuerpo de PUT /permisos/roles/{rolId}, D-066).
 * Sustituyen a todos los que tenia; la lista vacia los retira todos.
 */
public record DatosPermisos(List<String> permisos) {
}
