package reporte;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import paciente.Rol;
import paciente.Usuario;

/** Lanzador de la pantalla de informes de ocupación de CU30. */
public final class AppOcupacionAgendas {

    private AppOcupacionAgendas() {
    }

    public static void main(String[] args) {
        boolean simulado = args.length > 0
                && args[0].equals("--simulado");
        String urlServidor = simulado || args.length == 0
                ? "http://localhost:8080"
                : args[0];
        Usuario administrativo = new Usuario(
                System.getProperty("user.name"),
                Rol.PERSONAL_ADMINISTRATIVO);

        SwingUtilities.invokeLater(() -> {
            OcupacionAgendasService servicio = simulado
                    ? new OcupacionAgendasServiceSimulado()
                    : new OcupacionAgendasServiceHttp(urlServidor);
            JFrame ventana = new JFrame(
                    "CU30 - Ocupación de agendas");
            ventana.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            ventana.setContentPane(new PantallaOcupacionAgendas(
                    servicio, administrativo, true));
            ventana.setSize(1000, 500);
            ventana.setLocationRelativeTo(null);
            ventana.setVisible(true);
        });
    }
}
