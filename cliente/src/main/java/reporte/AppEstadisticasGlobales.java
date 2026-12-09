package reporte;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import paciente.Rol;
import paciente.Usuario;

/** Lanzador de la pantalla de estadísticas globales (CU43). */
public final class AppEstadisticasGlobales {

    private AppEstadisticasGlobales() {
    }

    public static void main(String[] args) {

        String urlServidor = args.length == 0
                ? "http://localhost:8080"
                : args[0];

        Usuario administrador = new Usuario(
                System.getProperty("user.name"),
                Rol.ADMINISTRADOR);

        SwingUtilities.invokeLater(() -> {

            EstadisticasGlobalesService servicio =
                    new EstadisticasGlobalesServiceHttp(
                            urlServidor);

            JFrame ventana = new JFrame(
                    "CU43 - Estadísticas globales del sistema");

            ventana.setDefaultCloseOperation(
                    JFrame.EXIT_ON_CLOSE);

            ventana.setContentPane(
                    new PantallaEstadisticasGlobales(
                            servicio,
                            administrador,
                            true));

            ventana.setSize(950, 400);

            ventana.setLocationRelativeTo(null);

            ventana.setVisible(true);
        });
    }
}