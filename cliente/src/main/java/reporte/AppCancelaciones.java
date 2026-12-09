package reporte;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import paciente.Rol;
import paciente.Usuario;

/** Lanzador de la pantalla de cancelaciones de citas (CU32). */
public final class AppCancelaciones {

    private AppCancelaciones() {
    }

    public static void main(String[] args) {

        String urlServidor = args.length == 0
                ? "http://localhost:8080"
                : args[0];

        Usuario administrativo = new Usuario(
                System.getProperty("user.name"),
                Rol.PERSONAL_ADMINISTRATIVO);

        SwingUtilities.invokeLater(() -> {

            CancelacionesService servicio =
                    new CancelacionesServiceHttp(urlServidor);

            JFrame ventana = new JFrame(
                    "CU32 - Informes de cancelaciones de citas");

            ventana.setDefaultCloseOperation(
                    JFrame.EXIT_ON_CLOSE);

            ventana.setContentPane(
                    new PantallaCancelaciones(
                            servicio, administrativo, true));

            ventana.setSize(800, 450);
            ventana.setLocationRelativeTo(null);
            ventana.setVisible(true);
        });
    }
}