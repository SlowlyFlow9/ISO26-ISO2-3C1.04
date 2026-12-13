package cita;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import paciente.PacientesServiceHttp;
import paciente.Rol;
import paciente.Usuario;

/**
 * CU25: lanzador de la pantalla de gestión de citas.
 *
 * Uso: AppGestionCitas [URL del servidor]
 */
public final class AppGestionCitas {

    private AppGestionCitas() {
    }

    public static void main(String[] args) {
        String url = args.length > 0 ? args[0] : "http://localhost:8080";
        Usuario usuario = new Usuario(System.getProperty("user.name"), Rol.PERSONAL_ADMINISTRATIVO);

        SwingUtilities.invokeLater(() -> {
            JFrame ventana = new JFrame("CU25 - Gestión de las citas de un paciente");
            ventana.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            ventana.setContentPane(new PantallaGestionCitas(
                    new CitasAdministracionServiceHttp(url), new PacientesServiceHttp(url), usuario));
            ventana.setSize(850, 600);
            ventana.setLocationRelativeTo(null);
            ventana.setVisible(true);
        });
    }
}
