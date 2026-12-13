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
                this::ejecutar,
                0,
                1,
                TimeUnit.DAYS);
    }

    // Si una ejecucion falla se registra y las siguientes siguen produciendose.
    void ejecutar() {
        try {
            servicio.generarNecesidadesCitas(LocalDateTime.now());
        } catch (RuntimeException e) {
            System.err.println("CU50: fallo al generar las necesidades de citas: " + e);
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
