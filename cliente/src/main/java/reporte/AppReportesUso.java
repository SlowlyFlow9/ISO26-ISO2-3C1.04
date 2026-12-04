package reporte;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import paciente.Rol;
import paciente.Usuario;

/** Lanzador de la pantalla de CU44. */
public final class AppReportesUso {

    private AppReportesUso() {
    }

    public static void main(String[] args) {

        String urlServidor = args.length > 0
                ? args[0]
                : "http://localhost:8080";

        Usuario administrador = new Usuario(
                System.getProperty("user.name"),
                Rol.ADMINISTRADOR);

        SwingUtilities.invokeLater(() -> {

            ReportesUsoService servicio;

            if (urlServidor.equals("--simulado")) {

                servicio =
                        new ReportesUsoServiceSimulado();

            } else {

                servicio =
                        new ReportesUsoServiceHttp(urlServidor);
            }

            JFrame ventana = new JFrame(
                    "CU44 - Reportes de uso");

            ventana.setDefaultCloseOperation(
                    JFrame.EXIT_ON_CLOSE);

            ventana.setContentPane(
                    new PantallaReportesUso(
                            servicio, administrador));

            ventana.setSize(950, 500);
            ventana.setLocationRelativeTo(null);
            ventana.setVisible(true);
        });
    }
}