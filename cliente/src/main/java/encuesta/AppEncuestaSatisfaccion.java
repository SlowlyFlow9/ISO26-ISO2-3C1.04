package encuesta;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import paciente.Rol;
import paciente.Usuario;

/**
 * CU08: Arranque de la encuesta de satisfacción.
 */

public final class AppEncuestaSatisfaccion {

    private AppEncuestaSatisfaccion() {
    }

    public static void main(String[] args) {

        String urlServidor = args.length > 0
                ? args[0]
                : "http://localhost:8080";

        String nombreUsuario = args.length > 1
                ? args[1]
                : System.getProperty("user.name");

        Usuario usuario = new Usuario(nombreUsuario, Rol.PACIENTE);

        EncuestasService servicio =
                new EncuestasServiceHttp(urlServidor);

        SwingUtilities.invokeLater(() -> {

            JFrame ventana = new JFrame(
                    "CU08 - Encuesta de satisfaccion");

            ventana.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

            ventana.setContentPane(
                    new PantallaEncuestaSatisfaccion(
                            servicio, usuario, true));

            ventana.setSize(750, 500);
            ventana.setLocationRelativeTo(null);
            ventana.setVisible(true);
        });
    }
}
