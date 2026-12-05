package reporte;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import paciente.Rol;
import paciente.Usuario;

/** Lanzador de la pantalla de tiempos de espera de CU31. */
public final class AppTiemposEspera {

    private AppTiemposEspera() {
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
            TiemposEsperaService servicio = simulado
                    ? new TiemposEsperaServiceSimulado()
                    : new TiemposEsperaServiceHttp(urlServidor);
            JFrame ventana = new JFrame(
                    "CU31 - Tiempos de espera");
            ventana.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            ventana.setContentPane(new PantallaTiemposEspera(
                    servicio, administrativo, true));
            ventana.setSize(1100, 500);
            ventana.setLocationRelativeTo(null);
            ventana.setVisible(true);
        });
    }
}
