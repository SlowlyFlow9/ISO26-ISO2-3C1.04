package rol;

import java.util.List;

import paciente.SinPermisoException;
import paciente.Usuario;

public interface RolesService {

    List<RolSistema> listar(Usuario usuario)
            throws SinPermisoException;

    RolSistema consultar(Usuario usuario, long id)
            throws SinPermisoException;

    RolSistema crear(Usuario usuario, DatosRol datos)
            throws SinPermisoException;

    RolSistema modificar(Usuario usuario,
            long id, DatosRol datos)
            throws SinPermisoException;

    void desactivar(Usuario usuario, long id)
            throws SinPermisoException;
}