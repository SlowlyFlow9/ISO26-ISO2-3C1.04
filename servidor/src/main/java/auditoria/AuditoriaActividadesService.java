package auditoria;

import java.util.List;
import java.util.Optional;

import paciente.SinPermisoException;
import paciente.Usuario;

/**
 * CU40 - Registro y consulta de las actividades de los usuarios (D-067).
 * Registrar lo usa el filtro HTTP; consultar solo lo puede usar el rol Administrador.
 */
public interface AuditoriaActividadesService {

    /**
     * Registra la peticion si modifica datos (POST, PUT, PATCH o DELETE) y su respuesta fue 2xx o 403.
     * Devuelve la actividad guardada, o vacio si la peticion no se audita.
     */
    Optional<ActividadUsuario> registrar(
            String usuario,
            String rol,
            String metodo,
            String ruta,
            int codigoRespuesta);

    //Actividades que cumplen el filtro, de la mas reciente a la mas antigua
    List<ActividadUsuario> consultar(
            Usuario solicitante,
            FiltroActividades filtro) throws SinPermisoException;
}
