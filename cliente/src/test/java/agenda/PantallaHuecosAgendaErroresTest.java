package agenda;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.Window;
import java.lang.reflect.Field;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import org.junit.jupiter.api.Test;

import paciente.Rol;
import paciente.Usuario;

/**
 * CU29 - Pruebas de errores del formulario.
 */
class PantallaHuecosAgendaErroresTest {

    // servicio falso para comprobar que no se crea ningun hueco cuando
    //los datos son incorrectos.
    private static class ServicioFalso
            implements HuecosAgendaService {

        int creaciones;

        @Override
        public HuecoAgenda crear(
                Usuario usuario, HuecoAgenda datos) {

            creaciones++;
            return datos;
        }

        @Override
        public List<HuecoAgenda> listarPorAgenda(
                Usuario usuario, long agendaId) {

            return List.of();
        }

        @Override
        public HuecoAgenda bloquear(
                Usuario usuario, long id) {

            return new HuecoAgenda();
        }

        @Override
        public HuecoAgenda liberar(
                Usuario usuario, long id) {

            return new HuecoAgenda();
        }
    }

    // Accede a los componentes privados para probar la pantalla sin modificar
    // su código original.
    private <T> T obtener(
            PantallaHuecosAgenda pantalla,
            String nombre,
            Class<T> tipo) {

        try {
            Field campo = PantallaHuecosAgenda.class
                    .getDeclaredField(nombre);

            campo.setAccessible(true);

            return tipo.cast(campo.get(pantalla));

        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @Test
    void crearConIdentificadorIncorrectoMuestraError()
            throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            ServicioFalso servicio = new ServicioFalso();

            Usuario usuario = new Usuario(
                    "Administrativo",
                    Rol.PERSONAL_ADMINISTRATIVO);

            PantallaHuecosAgenda pantalla =
                    new PantallaHuecosAgenda(
                            servicio, usuario);

            JTextField campoId = obtener(
                    pantalla,
                    "campoAgendaId",
                    JTextField.class);

            JButton botonCrear = obtener(
                    pantalla,
                    "botonCrear",
                    JButton.class);

            //simulamos un identificador incorrecto.
            campoId.setText("abc");

            AtomicBoolean mostroError =
                    new AtomicBoolean(false);

            // Cerramos automaticamente el dialogo de error para que la prueba
            //no se bloquee.
            Timer cerrarDialogo = new Timer(50, e -> {

                for (Window ventana : Window.getWindows()) {

                    if (ventana instanceof JDialog dialogo
                            && dialogo.isShowing()
                            && "Error".equals(dialogo.getTitle())) {

                        mostroError.set(true);
                        dialogo.dispose();
                    }
                }
            });

            cerrarDialogo.start();

            try {
                botonCrear.doClick();
            } finally {
                cerrarDialogo.stop();
            }

            // Debe mostrarse un error.
            assertTrue(mostroError.get());

            // No debe llamarse al servicio de creacion.
            assertEquals(0, servicio.creaciones);
        });
    }
}
