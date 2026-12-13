package agenda;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import paciente.Rol;
import paciente.Usuario;

/**
 * CU26 - Arranque de la pantalla de agendas médicas.
 *
 * Uso: AppAgendasMedicas [URL del servidor]
 */
public final class AppAgendasMedicas {

    private AppAgendasMedicas() {
    }

    public static void main(String[] args) {
        String url = args.length > 0 ? args[0] : "http://localhost:8080";
        Usuario usuario = new Usuario(System.getProperty("user.name"), Rol.PERSONAL_ADMINISTRATIVO);

        SwingUtilities.invokeLater(() -> {
            AgendasService servicio = new AgendasAdministracionServiceHttp(url);
            JFrame ventana = new JFrame("CU26 - Agendas médicas");
            ventana.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            ventana.setContentPane(new PantallaAgendasMedicas(servicio, usuario));
            ventana.setSize(900, 600);
            ventana.setLocationRelativeTo(null);
            ventana.setVisible(true);
        });
    }
}
