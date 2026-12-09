package permiso;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;

import paciente.ControlAcceso;
import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;
import rol.RolSistema;
import rol.RolesRepositorio;

/**
 * CU39 - Implementacion de la gestion de permisos (D-066).
 * Lee los roles de CU38 sin modificarlos y guarda cada cambio en el historial (D-017).
 */
public class PermisosServiceImpl implements PermisosService {

    private final RolesRepositorio roles;
    private final PermisosRepositorio permisos;

    public PermisosServiceImpl(RolesRepositorio roles, PermisosRepositorio permisos) {
        if (roles == null || permisos == null) {
            throw new IllegalArgumentException("Los repositorios son obligatorios");
        }
        this.roles = roles;
        this.permisos = permisos;
    }

    @Override
    public List<Permiso> consultarCatalogo(Usuario solicitante) throws SinPermisoException {
        ControlAcceso.exigir(solicitante, Rol.ADMINISTRADOR);
        return Permiso.CATALOGO;
    }

    @Override
    public List<String> consultarPermisosDeRol(Usuario solicitante, long rolId) throws SinPermisoException {
        ControlAcceso.exigir(solicitante, Rol.ADMINISTRADOR);
        return permisosDe(buscarRol(rolId));
    }

    @Override
    public synchronized List<String> asignarPermisos(Usuario solicitante, long rolId, DatosPermisos datos)
            throws SinPermisoException {

        //1. Comprobar el rol del usuario
        ControlAcceso.exigir(solicitante, Rol.ADMINISTRADOR);

        //2. El rol debe existir y ser personalizado y activo
        RolSistema rol = buscarRol(rolId);
        if (rol.basico()) {
            throw new PermisosNoModificablesException("Los permisos de un rol basico no se pueden modificar");
        }
        if (!rol.activo()) {
            throw new PermisosNoModificablesException("Los permisos de un rol inactivo no se pueden modificar");
        }

        //3. Todos los permisos deben existir en el catalogo
        if (datos == null || datos.permisos() == null) {
            throw new IllegalArgumentException("Faltan los permisos que se asignan");
        }
        if (datos.permisos().stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("La lista de permisos contiene un permiso vacio");
        }
        for (String codigo : datos.permisos()) {
            if (!Permiso.existe(codigo)) {
                throw new IllegalArgumentException("El permiso " + codigo + " no existe en el catalogo");
            }
        }

        //4. La nueva lista, sin repetidos y en el orden del catalogo, debe ser distinta de la actual
        List<String> anteriores = permisos.permisosDe(rolId);
        List<String> nuevos = ordenados(datos.permisos());
        if (nuevos.equals(anteriores)) {
            throw new IllegalArgumentException("Los permisos son iguales a los actuales");
        }

        //5. Sustituir el conjunto completo y registrar el cambio (D-017)
        permisos.guardar(rolId, nuevos);
        permisos.guardarCambio(new CambioPermisos(0, rolId, anteriores, nuevos,
                solicitante.nombre(), LocalDateTime.now()));
        return nuevos;
    }

    @Override
    public List<CambioPermisos> consultarHistorial(Usuario solicitante, long rolId) throws SinPermisoException {
        ControlAcceso.exigir(solicitante, Rol.ADMINISTRADOR);
        buscarRol(rolId);
        return permisos.historial(rolId);
    }

    // ---- Utilidades ----

    //Los roles basicos tienen sus permisos fijos; los personalizados, los asignados
    private List<String> permisosDe(RolSistema rol) {
        if (rol.basico()) {
            return Permiso.PERMISOS_BASICOS.getOrDefault(rol.nombre(), List.of());
        }
        return permisos.permisosDe(rol.id());
    }

    private RolSistema buscarRol(long rolId) {
        if (rolId <= 0) {
            throw new IllegalArgumentException("El identificador del rol debe ser positivo");
        }
        return roles.buscarPorId(rolId)
                .orElseThrow(() -> new NoSuchElementException("Rol no encontrado"));
    }

    //Sin repetidos y en el orden del catalogo
    private static List<String> ordenados(List<String> codigos) {
        Set<String> unicos = new LinkedHashSet<>(codigos);
        List<String> resultado = new ArrayList<>();
        for (Permiso permiso : Permiso.CATALOGO) {
            if (unicos.contains(permiso.codigo())) {
                resultado.add(permiso.codigo());
            }
        }
        return List.copyOf(resultado);
    }
}
