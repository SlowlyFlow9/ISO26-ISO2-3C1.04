package rol;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

import paciente.ControlAcceso;
import paciente.DatosInvalidosException;
import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

/** CU38: reglas de negocio de la gestión de roles (D-053). */
public class RolesServiceImpl implements RolesService {

    private final RolesRepositorio repositorio;

    public RolesServiceImpl(RolesRepositorio repositorio) {
        this.repositorio = repositorio;
    }

    @Override
    public List<RolSistema> listar(Usuario solicitante)
            throws SinPermisoException {

        exigirAdministrador(solicitante);

        return repositorio.todos().stream()
                .sorted(Comparator.comparingLong(RolSistema::id))
                .toList();
    }

    @Override
    public RolSistema consultar(Usuario solicitante, long id)
            throws SinPermisoException,
            RolNoEncontradoException {

        exigirAdministrador(solicitante);
        return obtener(id);
    }

    @Override
    public synchronized RolSistema crear(
            Usuario solicitante, DatosRol datos)
            throws SinPermisoException,
            DatosInvalidosException,
            RolDuplicadoException {

        exigirAdministrador(solicitante);
        validar(datos);
        comprobarNombre(datos.nombre(), 0);

        RolSistema rol = new RolSistema(
                0,
                datos.nombre().trim(),
                descripcion(datos),
                true,
                false,
                solicitante.nombre(),
                LocalDateTime.now());

        return repositorio.guardar(rol);
    }

    @Override
    public synchronized RolSistema modificar(
            Usuario solicitante, long id, DatosRol datos)
            throws SinPermisoException,
            DatosInvalidosException,
            RolNoEncontradoException,
            RolDuplicadoException,
            RolProtegidoException {

        exigirAdministrador(solicitante);

        RolSistema actual = obtener(id);

        comprobarProteccion(actual);
        validar(datos);
        comprobarNombre(datos.nombre(), id);

        RolSistema modificado = actual.conDatos(
                datos.nombre().trim(),
                descripcion(datos),
                solicitante.nombre(),
                LocalDateTime.now());

        return repositorio.guardar(modificado);
    }

    @Override
    public synchronized void desactivar(
            Usuario solicitante, long id)
            throws SinPermisoException,
            RolNoEncontradoException,
            RolProtegidoException {

        exigirAdministrador(solicitante);

        RolSistema actual = obtener(id);

        comprobarProteccion(actual);

        if (!actual.activo()) {
            return;
        }

        repositorio.guardar(actual.desactivado(
                solicitante.nombre(),
                LocalDateTime.now()));
    }

    private static void exigirAdministrador(
            Usuario solicitante)
            throws SinPermisoException {

        ControlAcceso.exigir(
                solicitante, Rol.ADMINISTRADOR);
    }

    private RolSistema obtener(long id)
            throws RolNoEncontradoException {

        return repositorio.buscarPorId(id)
                .orElseThrow(() ->
                        new RolNoEncontradoException(
                                "No existe el rol con id " + id));
    }

    private void comprobarNombre(String nombre, long id)
            throws RolDuplicadoException {

        RolSistema existente = repositorio
                .buscarPorNombre(nombre)
                .orElse(null);

        if (existente != null && existente.id() != id) {
            throw new RolDuplicadoException(
                    "Ya existe un rol con ese nombre");
        }
    }

    private static void comprobarProteccion(RolSistema rol)
            throws RolProtegidoException {

        if (rol.basico()) {
            throw new RolProtegidoException(
                    "No se puede modificar ni desactivar un rol básico");
        }
    }

    private static void validar(DatosRol datos)
            throws DatosInvalidosException {

        if (datos == null || datos.nombre() == null
                || datos.nombre().isBlank()) {

            throw new DatosInvalidosException(
                    List.of("El nombre es obligatorio"));
        }
    }

    private static String descripcion(DatosRol datos) {
        return datos.descripcion() == null
                ? "" : datos.descripcion().trim();
    }
}