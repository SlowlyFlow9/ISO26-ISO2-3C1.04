package solicitud;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import paciente.Rol;
import paciente.Usuario;

/** Lanzador de la pantalla de consulta de estadísticas de CU21. */
public final class AppEstadisticasSolicitudes {

    private AppEstadisticasSolicitudes() { }

    public static void main(String[] args) {
        boolean simulado = args.length > 0
                && args[0].equals("--simulado");
        String urlServidor = simulado || args.length == 0
                ? "http://localhost:8080"
                : args[0];
        Usuario medico = new Usuario(
                System.getProperty("user.name"),
                Rol.MEDICO,
                1L);

        SwingUtilities.invokeLater(() -> {
            EstadisticasSolicitudesService servicio = simulado
                    ? new EstadisticasSolicitudesServiceSimulado()
                    : new EstadisticasSolicitudesServiceHttp(urlServidor);

            JFrame ventana = new JFrame(
                    "CU21 - Estadísticas de solicitudes");
            ventana.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            ventana.setContentPane(
                    new PantallaEstadisticasSolicitudes(
                            servicio, medico, true));
            ventana.setSize(1000, 500);
            ventana.setLocationRelativeTo(null);
            ventana.setVisible(true);
        });
    }
}
