package notificacion;

import java.time.LocalDateTime;

/**
 * CU49 - Generacion de recordatorios automaticos de las citas proximas (D-075).
 * La usa el temporizador del servidor; no tiene ruta HTTP ni control de rol.
 */
public interface RecordatoriosService {

    /**
     * Crea una notificacion de recordatorio para cada cita programada o confirmada que empieza
     * despues de {@code ahora} y como mucho 24 horas despues, si aun no la tiene.
     * Devuelve cuantos recordatorios ha creado.
     */
    int generarRecordatorios(LocalDateTime ahora);
}
