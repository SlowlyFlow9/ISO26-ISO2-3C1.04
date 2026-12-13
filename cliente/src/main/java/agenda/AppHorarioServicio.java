package agenda;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import paciente.Rol;
import paciente.Usuario;

/**
 * CU35 - Arranque de la pantalla de horarios del servicio.
 *
 * Uso: AppHorarioServicio [URL del servidor]
 */
public final class AppHorarioServicio {

    private AppHorarioServicio() {
    }

    public static void main(String[] args) {
        String url = args.length > 0 ? args[0] : "http://localhost:8080";
        Usuario usuario = new Usuario(System.getProperty("user.name"), Rol.ADMINISTRADOR);

        SwingUtilities.invokeLater(() -> {
            HorarioServicioService servicio = new HorarioServicioServiceHttp(url);
            JFrame ventana = new JFrame("CU35 - Horarios del servicio");
            ventana.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            ventana.setContentPane(new PantallaHorarioServicio(servicio, usuario));
            ventana.setSize(750, 500);
            ventana.setLocationRelativeTo(null);
            ventana.setVisible(true);
        });
    }
}
