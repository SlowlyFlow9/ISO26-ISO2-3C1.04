package auditoria;

import java.time.LocalDateTime;

/**
 * CU40 - Cliente. Actividad de un usuario que modifica datos, tal como la devuelve
 * GET /auditoria/actividades (D-067). No incluye los datos modificados.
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
}
