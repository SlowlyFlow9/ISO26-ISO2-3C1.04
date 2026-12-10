package notificacion;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;

import cita.Cita;
import cita.CitasRepositorio;
import cita.EstadoCita;

/**
 * CU49 - Implementacion de los recordatorios automaticos (D-073).
 * Lee las citas sin modificarlas y guarda cada recordatorio como notificacion de CU05 (D-047).
 */
public class RecordatoriosServiceImpl implements RecordatoriosService {

    /** Antelacion con la que se avisa de una cita (D-073). */
    public static final Duration ANTELACION = Duration.ofHours(24);

    static final String TITULO = "Recordatorio de cita";

    private static final DateTimeFormatter FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    private final CitasRepositorio citas;
    private final NotificacionesRepositorio notificaciones;
    private final RecordatoriosRepositorio recordatorios;

    public RecordatoriosServiceImpl(
            CitasRepositorio citas,
            NotificacionesRepositorio notificaciones,
            RecordatoriosRepositorio recordatorios) {

        if (citas == null || notificaciones == null || recordatorios == null) {
            throw new IllegalArgumentException("Los repositorios son obligatorios");
        }
        this.citas = citas;
        this.notificaciones = notificaciones;
        this.recordatorios = recordatorios;
    }

    @Override
    public synchronized int generarRecordatorios(LocalDateTime ahora) {
        if (ahora == null) {
            throw new IllegalArgumentException("La fecha actual es obligatoria");
        }
        LocalDateTime limite = ahora.plus(ANTELACION);

        //1. Citas vigentes que empiezan en las proximas 24 horas y aun no tienen recordatorio
        List<Cita> pendientes = citas.todas().stream()
                .filter(c -> c.getId() != null && c.getFechaHora() != null)
                .filter(c -> c.getEstado() == EstadoCita.PROGRAMADA || c.getEstado() == EstadoCita.CONFIRMADA)
                .filter(c -> c.getFechaHora().isAfter(ahora) && !c.getFechaHora().isAfter(limite))
                .filter(c -> !recordatorios.avisada(c.getId()))
                .sorted(Comparator.comparing(Cita::getFechaHora).thenComparing(Cita::getId))
                .toList();

        //2. Un recordatorio por cita, como notificacion no leida del paciente y sin datos clinicos
        for (Cita cita : pendientes) {
            notificaciones.guardar(new Notificacion(
                    0,
                    cita.getPacienteId(),
                    TITULO,
                    mensaje(cita.getFechaHora()),
                    ahora,
                    false));
            recordatorios.marcarAvisada(cita.getId());
        }
        return pendientes.size();
    }

    //Mensaje del recordatorio: solo la fecha y la hora de la cita
    static String mensaje(LocalDateTime fechaHora) {
        return "Tiene una cita el " + fechaHora.format(FECHA) + " a las " + fechaHora.format(HORA) + ".";
    }
}
