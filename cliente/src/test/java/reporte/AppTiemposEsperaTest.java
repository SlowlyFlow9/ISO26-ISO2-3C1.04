package reporte;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Frame;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;

class AppTiemposEsperaTest {

    @Test
    void mainAbreLaPantallaConServicioSimulado() throws Exception {
        AppTiemposEspera.main(new String[] {"--simulado"});

        SwingUtilities.invokeAndWait(() -> {
            JFrame ventana = buscarVentana();
            assertTrue(ventana.isVisible());
            assertInstanceOf(
                    PantallaTiemposEspera.class,
                    ventana.getContentPane());
            ventana.dispose();
        });
    }

    private static JFrame buscarVentana() {
        for (Frame frame : Frame.getFrames()) {
            if (frame instanceof JFrame ventana
                    && "CU31 - Tiempos de espera"
                            .equals(ventana.getTitle())) {
                return ventana;
            }
        }
        throw new AssertionError("No se abrió la pantalla de CU31");
    }
}
