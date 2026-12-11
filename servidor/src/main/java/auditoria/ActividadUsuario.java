package auditoria;

import java.time.LocalDateTime;

/**
 * CU40 - Actividad de un usuario que modifica datos (D-067): quien, con que rol, cuando, que operacion,
 * sobre que recurso y con que resultado. No guarda el cuerpo de la peticion ni los datos modificados.
 */
public record ActividadUsuario(
        long id,
        String usuario,
        String rol,
        LocalDateTime fechaHora,
        OperacionActividad operacion,
        String recurso,
        Long recursoId,
        ResultadoActividad resultado) {

    //Devuelve una copia de la actividad con otro id (lo asigna el repositorio)
    public ActividadUsuario conId(long nuevoId) {
        return new ActividadUsuario(nuevoId, usuario, rol, fechaHora, operacion, recurso, recursoId, resultado);
    }
}
