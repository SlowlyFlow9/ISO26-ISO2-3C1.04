package integracion;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import paciente.Rol;
import paciente.Usuario;

/** Lanzador de la pantalla de configuración de CU42. */
public final class AppSistemasHospitalarios {

    private AppSistemasHospitalarios() {
    }

    public static void main(String[] args) {
        String urlServidor = args.length > 0
                ? args[0]
                : "http://localhost:8080";
        Usuario administrador = new Usuario(
                System.getProperty("user.name"),
                Rol.ADMINISTRADOR);

        SwingUtilities.invokeLater(() -> {
            SistemasHospitalariosService servicio =
                    "--simulado".equals(urlServidor)
                            ? new SistemasHospitalariosServiceSimulado()
                            : new SistemasHospitalariosServiceHttp(
                                    urlServidor);
            JFrame ventana = new JFrame(
                    "CU42 - Sistemas hospitalarios");
            ventana.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            ventana.setContentPane(
                    new PantallaSistemasHospitalarios(
                            servicio, administrador));
            ventana.setSize(950, 600);
            ventana.setLocationRelativeTo(null);
            ventana.setVisible(true);
        });
    }
}
