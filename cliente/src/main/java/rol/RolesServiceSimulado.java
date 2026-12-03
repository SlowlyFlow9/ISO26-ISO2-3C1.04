package rol;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

/** Permite probar el cliente sin conectar con el servidor. */
public class RolesServiceSimulado implements RolesService {

    private final List<RolSistema> roles = new ArrayList<>();

    private long siguienteId = 1;

    public RolesServiceSimulado() {

        for (Rol rol : Rol.values()) {

            roles.add(new RolSistema(
                    siguienteId++,
                    rol.name(),
                    "Rol básico del sistema",
                    true,
                    true,
                    "Sistema",
                    LocalDateTime.now()));
        }
    }

    @Override
    public List<RolSistema> listar(Usuario usuario)
            throws SinPermisoException {

        comprobarPermiso(usuario);

        return List.copyOf(roles);
    }

    @Override
    public RolSistema consultar(Usuario usuario, long id)
            throws SinPermisoException {

        comprobarPermiso(usuario);

        return buscar(id);
    }

    @Override
    public RolSistema crear(
            Usuario usuario, DatosRol datos)
            throws SinPermisoException {

        comprobarPermiso(usuario);

        DatosRol validos = validar(datos);

        comprobarDuplicado(validos.nombre(), 0);

        RolSistema creado = new RolSistema(
                siguienteId++,
                validos.nombre(),
                validos.descripcion(),
                true,
                false,
                usuario.nombre(),
                LocalDateTime.now());

        roles.add(creado);

        return creado;
    }

    @Override
    public RolSistema modificar(
            Usuario usuario, long id, DatosRol datos)
            throws SinPermisoException {

        comprobarPermiso(usuario);

        RolSistema actual = buscar(id);

        comprobarProteccion(actual);

        DatosRol validos = validar(datos);

        comprobarDuplicado(validos.nombre(), id);

        RolSistema modificado = new RolSistema(
                id,
                validos.nombre(),
                validos.descripcion(),
                actual.activo(),
                actual.basico(),
                usuario.nombre(),
                LocalDateTime.now());

        roles.set(roles.indexOf(actual), modificado);

        return modificado;
    }

    @Override
    public void desactivar(Usuario usuario, long id)
            throws SinPermisoException {

        comprobarPermiso(usuario);

        RolSistema actual = buscar(id);

        comprobarProteccion(actual);

        if (!actual.activo()) {
            return;
        }

        RolSistema desactivado = new RolSistema(
                actual.id(),
                actual.nombre(),
                actual.descripcion(),
                false,
                actual.basico(),
                usuario.nombre(),
                LocalDateTime.now());

        roles.set(roles.indexOf(actual), desactivado);
    }

    private RolSistema buscar(long id) {

        return roles.stream()
                .filter(rol -> rol.id() == id)
                .findFirst()
                .orElseThrow(() -> new NoSuchElementException(
                        "No existe el rol con id " + id));
    }

    private void comprobarDuplicado(String nombre, long id) {

        for (RolSistema rol : roles) {

            if (rol.id() != id
                    && rol.nombre().equalsIgnoreCase(nombre)) {

                throw new IllegalArgumentException(
                        "Ya existe un rol con ese nombre");
            }
        }
    }

    private static void comprobarProteccion(RolSistema rol) {

        if (rol.basico()) {
            throw new IllegalArgumentException(
                    "No se puede modificar ni desactivar un rol básico");
        }
    }

    private static DatosRol validar(DatosRol datos) {

        if (datos == null) {
            throw new IllegalArgumentException(
                    "Los datos son obligatorios");
        }

        return ValidadorRol.validar(
                datos.nombre(), datos.descripcion());
    }

    private static void comprobarPermiso(Usuario usuario)
            throws SinPermisoException {

        if (usuario == null
                || usuario.nombre() == null
                || usuario.nombre().isBlank()
                || usuario.rol() != Rol.ADMINISTRADOR) {

            throw new SinPermisoException(
                    "Se requiere un Administrador del Sistema");
        }
    }
}