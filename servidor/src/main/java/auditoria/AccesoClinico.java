package auditoria;

import java.time.LocalDateTime;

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
