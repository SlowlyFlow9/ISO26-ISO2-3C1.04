package rol;

import java.util.List;
import java.util.Optional;

public interface RolesRepositorio {

    RolSistema guardar(RolSistema rol);

    Optional<RolSistema> buscarPorId(long id);

    Optional<RolSistema> buscarPorNombre(String nombre);

    List<RolSistema> todos();
}