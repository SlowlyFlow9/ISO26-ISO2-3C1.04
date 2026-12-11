package rol;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import paciente.Rol;
import paciente.Usuario;

/** Lanzador de la pantalla de CU38. */
public final class AppRoles {

    private AppRoles() {
    }

    public static void main(String[] args) {

        String urlServidor = args.length > 0
                ? args[0]
                : "http://localhost:8080";

        Usuario administrador = new Usuario(
                System.getProperty("user.name"),
                Rol.ADMINISTRADOR);

        SwingUtilities.invokeLater(() -> {

            RolesService servicio;

            if (urlServidor.equals("--simulado")) {

                servicio = new RolesServiceSimulado();

            } else {

                servicio = new RolesServiceHttp(urlServidor);
            }

            JFrame ventana = new JFrame(
                    "CU38 - Gestión de roles");

            ventana.setDefaultCloseOperation(
                    JFrame.EXIT_ON_CLOSE);

            ventana.setContentPane(
                    new PantallaRoles(servicio, administrador));

            ventana.setSize(950, 500);
            ventana.setLocationRelativeTo(null);
            ventana.setVisible(true);
        });
    }
}