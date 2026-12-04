package rol;

import java.util.List;

import paciente.DatosInvalidosException;
import paciente.SinPermisoException;
import paciente.Usuario;

public interface RolesService {

    List<RolSistema> listar(Usuario solicitante)
            throws SinPermisoException;

    RolSistema consultar(Usuario solicitante, long id)
            throws SinPermisoException,
            RolNoEncontradoException;

    RolSistema crear(Usuario solicitante, DatosRol datos)
            throws SinPermisoException,
            DatosInvalidosException,
            RolDuplicadoException;

    RolSistema modificar(Usuario solicitante,
            long id, DatosRol datos)
            throws SinPermisoException,
            DatosInvalidosException,
            RolNoEncontradoException,
            RolDuplicadoException,
            RolProtegidoException;

    void desactivar(Usuario solicitante, long id)
            throws SinPermisoException,
            RolNoEncontradoException,
            RolProtegidoException;
}