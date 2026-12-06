package auditoria;

import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import paciente.Rol;
import paciente.Usuario;

/** Lanzador de la pantalla de auditoría de CU41. */
public final class AppAuditoriaAccesos {

    private AppAuditoriaAccesos() {
    }

    public static void main(String[] args) {
        String urlServidor = args.length > 0
                ? args[0]
                : "http://localhost:8080";
        Usuario administrador = new Usuario(
                System.getProperty("user.name"),
                Rol.ADMINISTRADOR);

        SwingUtilities.invokeLater(() -> {
            AuditoriaAccesosService servicio =
                    "--simulado".equals(urlServidor)
                            ? new AuditoriaAccesosServiceSimulado()
                            : new AuditoriaAccesosServiceHttp(urlServidor);

            JFrame ventana = new JFrame(
                    "CU41 - Auditoría de accesos clínicos");
            ventana.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            ventana.setContentPane(
                    new PantallaAuditoriaAccesos(
                            servicio, administrador));
            ventana.setSize(1000, 500);
            ventana.setLocationRelativeTo(null);
            ventana.setVisible(true);
        });
    }
}
