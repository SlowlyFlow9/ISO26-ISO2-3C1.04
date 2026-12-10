package notificacion;

/**
 * CU49 - Registro de las citas que ya tienen recordatorio, para no avisar dos veces (D-073).
 */
public interface RecordatoriosRepositorio {

    //Indica si la cita ya tiene recordatorio
    boolean avisada(long citaId);

    //Apunta que la cita ya tiene recordatorio
    void marcarAvisada(long citaId);
}
