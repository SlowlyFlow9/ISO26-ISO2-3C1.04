package rol;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import paciente.Rol;

/** Almacenamiento en memoria siguiendo D-024 y D-053. */
public class RolesRepositorioMemoria
        implements RolesRepositorio {

    private final Map<Long, RolSistema> roles =
            new LinkedHashMap<>();

    private long siguienteId = 1;

    public RolesRepositorioMemoria() {
        // Los roles básicos existen desde el inicio.
        for (Rol rol : Rol.values()) {
            guardar(new RolSistema(
                    0,
                    rol.name(),
                    "Rol básico del sistema",
                    true,
                    true,
                    "Sistema",
                    LocalDateTime.now()));
        }
    }

    @Override
    public synchronized RolSistema guardar(RolSistema rol) {

        if (rol == null || rol.id() < 0) {
            throw new IllegalArgumentException(
                    "El rol no es válido");
        }

        RolSistema guardado = rol.id() == 0
                ? rol.conId(siguienteId++)
                : rol;

        roles.put(guardado.id(), guardado);

        siguienteId = Math.max(
                siguienteId, guardado.id() + 1);

        return guardado;
    }

    @Override
    public synchronized Optional<RolSistema>
            buscarPorId(long id) {

        return Optional.ofNullable(roles.get(id));
    }

    @Override
    public synchronized Optional<RolSistema>
            buscarPorNombre(String nombre) {

        String buscado = normalizar(nombre);

        return roles.values().stream()
                .filter(rol -> normalizar(rol.nombre())
                        .equals(buscado))
                .findFirst();
    }

    @Override
    public synchronized List<RolSistema> todos() {
        return new ArrayList<>(roles.values());
    }

    private static String normalizar(String texto) {
        return texto == null ? ""
                : texto.trim().toLowerCase(Locale.ROOT);
    }
}