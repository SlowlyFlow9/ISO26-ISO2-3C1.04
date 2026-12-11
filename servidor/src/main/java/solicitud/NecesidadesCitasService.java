package solicitud;

import java.time.LocalDateTime;
import java.util.List;

public interface NecesidadesCitasService {

    /**
     * Genera las solicitudes pendientes correspondientes a revisiones vencidas.
     */
    List<NecesidadCitaPeriodica> generarNecesidadesCitas(LocalDateTime ahora);
}
