package solicitud;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import paciente.Rol;
import paciente.Usuario;

/**
 * CU10: Arranque de la consulta de revisiones periódicas.
 */

public final class AppRevisionesPeriodicas {

    private AppRevisionesPeriodicas() {
    }

    public static void main(String[] args) {

        String urlServidor = args.length > 0
                ? args[0]
                : "http://localhost:8080";

        String nombreUsuario = args.length > 1
                ? args[1]
                : System.getProperty("user.name");

        Usuario usuario = new Usuario(nombreUsuario, Rol.PACIENTE);

        SeguimientosService servicio =
                new SeguimientosServiceHttp(urlServidor);

        SwingUtilities.invokeLater(() -> {

            JFrame ventana = new JFrame(
                    "CU10 - Mis revisiones periodicas");

            ventana.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

            ventana.setContentPane(
                    new PantallaRevisionesPeriodicas(
                            servicio, usuario, true));

            ventana.setSize(750, 400);
            ventana.setLocationRelativeTo(null);
            ventana.setVisible(true);
        });
    }
}
