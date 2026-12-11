package auditoria;

import java.util.List;

public interface AccesosAuditoriaRepositorio {

    AccesoClinico guardar(AccesoClinico acceso);

    List<AccesoClinico> listar();
}
