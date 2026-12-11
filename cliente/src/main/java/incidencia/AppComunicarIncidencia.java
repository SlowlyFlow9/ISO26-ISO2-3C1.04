package incidencia;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import cita.CitasService;
import cita.CitasServiceHttp;
import paciente.Rol;
import paciente.Usuario;

/**
 * CU07: Arranque del formulario de incidencias
 */

public final class AppComunicarIncidencia {

    private AppComunicarIncidencia() {
    }

    public static void main(String[] args) {

        String urlServidor = args.length > 0
                ? args[0]
                : "http://localhost:8080";

        String nombreUsuario = args.length > 1
                ? args[1]
                : System.getProperty("user.name");

        Usuario usuario = new Usuario(
                nombreUsuario, Rol.PACIENTE);

        IncidenciasPacienteService servicio =
                new IncidenciasPacienteServiceHttp(
                        urlServidor);

        CitasService servicioCitas =
                new CitasServiceHttp(urlServidor);

        SwingUtilities.invokeLater(() -> {

            JFrame ventana = new JFrame(
                    "CU07 - Comunicar incidencias");

            ventana.setDefaultCloseOperation(
                    JFrame.EXIT_ON_CLOSE);

            ventana.setContentPane(
                    new PantallaComunicarIncidencia(
                            servicio,
                            servicioCitas,
                            usuario,
                            true));

            ventana.setSize(750, 450);
            ventana.setLocationRelativeTo(null);
            ventana.setVisible(true);
        });
    }
}
