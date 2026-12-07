package auditoria;

import java.time.LocalDateTime;

/** Metadatos de un acceso a datos clínicos auditado. */
public record AccesoClinico(
        long id,
        String usuario,
        String rol,
        LocalDateTime fechaHora,
        String operacion,
        String recurso,
        Long recursoId,
        ResultadoAcceso resultado) {
}
