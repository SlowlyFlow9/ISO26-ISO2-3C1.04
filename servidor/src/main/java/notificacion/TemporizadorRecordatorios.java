package notificacion;

import java.time.LocalDateTime;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * CU49 - Temporizador que genera los recordatorios automaticos (D-075): se ejecuta al iniciarse
 * y despues cada hora, en un hilo propio que no impide que el servidor termine, como el de CU50 (D-070).
 */
public class TemporizadorRecordatorios implements AutoCloseable {

    /** Cada cuanto se revisan las citas proximas. */
    public static final long PERIODO_MINUTOS = 60;

    private final RecordatoriosService servicio;
    private final Supplier<LocalDateTime> reloj;
    private ScheduledExecutorService executor;

    public TemporizadorRecordatorios(RecordatoriosService servicio) {
        this(servicio, LocalDateTime::now);
    }

    //El reloj se puede cambiar en las pruebas
    TemporizadorRecordatorios(RecordatoriosService servicio, Supplier<LocalDateTime> reloj) {
        if (servicio == null || reloj == null) {
            throw new IllegalArgumentException("El servicio y el reloj son obligatorios");
        }
        this.servicio = servicio;
        this.reloj = reloj;
    }

    /** Arranca el temporizador; si ya esta en marcha no hace nada. */
    public synchronized void iniciar() {
        if (enMarcha()) {
            return;
        }
        executor = Executors.newSingleThreadScheduledExecutor(tarea -> {
            Thread hilo = new Thread(tarea, "temporizador-recordatorios");
            hilo.setDaemon(true);
            return hilo;
        });
        executor.scheduleAtFixedRate(this::ejecutar, 0, PERIODO_MINUTOS, TimeUnit.MINUTES);
    }

    /** Indica si el temporizador esta en marcha. */
    public synchronized boolean enMarcha() {
        return executor != null && !executor.isShutdown();
    }

    //Una ejecucion: si falla, se ignora para que las siguientes sigan produciendose
    int ejecutar() {
        try {
            return servicio.generarRecordatorios(reloj.get());
        } catch (RuntimeException e) {
            return 0;
        }
    }

    @Override
    public synchronized void close() {
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
    }
}
