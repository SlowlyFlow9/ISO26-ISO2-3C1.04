package auditoria;

import java.util.List;

/**
 * CU40 - Almacenamiento del registro de actividades de los usuarios (D-067).
 */
public interface ActividadesRepositorio {

    //Guarda una actividad; si su id es 0 se le asigna uno nuevo
    ActividadUsuario guardar(ActividadUsuario actividad);

    //Todas las actividades, en el orden en que se guardaron
    List<ActividadUsuario> todas();
}
