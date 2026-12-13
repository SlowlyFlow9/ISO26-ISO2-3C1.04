package solicitud;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

class TemporizadorNecesidadesCitasTest {

    @Test
    void generaAlIniciarse() throws InterruptedException {
        CountDownLatch llamada = new CountDownLatch(1);
        try (TemporizadorNecesidadesCitas temporizador = new TemporizadorNecesidadesCitas(ahora -> {
            llamada.countDown();
            return List.of();
        })) {
            temporizador.iniciar();
            temporizador.iniciar();
            assertTrue(llamada.await(5, TimeUnit.SECONDS));
        }
    }

    @Test
    void unFalloNoSePropaga() {
        TemporizadorNecesidadesCitas temporizador = new TemporizadorNecesidadesCitas(ahora -> {
            throw new IllegalStateException("fallo");
        });
        assertDoesNotThrow(temporizador::ejecutar);
    }

    @Test
    void exigeElServicio() {
        assertThrows(IllegalArgumentException.class, () -> new TemporizadorNecesidadesCitas(null));
    }
}
