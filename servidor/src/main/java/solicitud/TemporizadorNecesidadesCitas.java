package solicitud;

import java.time.LocalDateTime;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * CU50: temporizador diario que genera necesidades de citas periodicas.
 */
public class TemporizadorNecesidadesCitas implements AutoCloseable {

    private final NecesidadesCitasService servicio;
    private ScheduledExecutorService executor;

    public TemporizadorNecesidadesCitas(NecesidadesCitasService servicio) {
        if (servicio == null) {
            throw new IllegalArgumentException(
                    "El servicio es obligatorio");
        }
        this.servicio = servicio;
    }

    public synchronized void iniciar() {
        if (executor != null && !executor.isShutdown()) {
            return;
        }

        executor = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread hilo = new Thread(runnable, "temporizador-citas-periodicas");
            hilo.setDaemon(true);
            return hilo;
        });

        executor.scheduleAtFixedRate(
                () -> servicio.generarNecesidadesCitas(LocalDateTime.now()),
                0,
                1,
                TimeUnit.DAYS);
    }

    @Override
    public synchronized void close() {
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
    }
}
