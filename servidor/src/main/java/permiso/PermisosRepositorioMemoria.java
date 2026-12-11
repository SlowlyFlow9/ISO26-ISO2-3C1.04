package permiso;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * CU39 - Permisos de los roles y su historial en memoria (D-024).
 */
public class PermisosRepositorioMemoria implements PermisosRepositorio {

    private final Map<Long, List<String>> permisosPorRol = new HashMap<>();
    private final List<CambioPermisos> cambios = new ArrayList<>();
    private long siguienteId = 1;

    @Override
    public synchronized List<String> permisosDe(long rolId) {
        return permisosPorRol.getOrDefault(rolId, List.of());
    }

    @Override
    public synchronized void guardar(long rolId, List<String> permisos) {
        if (permisos == null) {
            throw new IllegalArgumentException("Los permisos no pueden ser nulos");
        }
        permisosPorRol.put(rolId, List.copyOf(permisos));
    }

    @Override
    public synchronized CambioPermisos guardarCambio(CambioPermisos cambio) {
        if (cambio == null) {
            throw new IllegalArgumentException("El cambio de permisos no puede ser nulo");
        }
        if (cambio.id() < 0) {
            throw new IllegalArgumentException("El identificador no puede ser negativo");
        }
        CambioPermisos guardado = cambio.id() == 0 ? cambio.conId(siguienteId++) : cambio;
        siguienteId = Math.max(siguienteId, guardado.id() + 1);
        cambios.add(guardado);
        return guardado;
    }

    @Override
    public synchronized List<CambioPermisos> historial(long rolId) {
        List<CambioPermisos> resultado = new ArrayList<>();
        for (CambioPermisos cambio : cambios) {
            if (cambio.rolId() == rolId) {
                resultado.add(0, cambio);
            }
        }
        return resultado;
    }
}
