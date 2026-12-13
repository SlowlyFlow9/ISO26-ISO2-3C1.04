package tipoprueba;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import paciente.Usuario;

/**
 * CU33: lanzador de la pantalla de tipos de prueba.
 *
 * Uso: AppTiposPrueba [URL del servidor]
 */
public class AppTiposPrueba {
    public static void main(String[] args) {
        String url = args.length > 0 ? args[0] : "http://localhost:8080";
        Usuario usuario = new Usuario(System.getProperty("user.name"), paciente.Rol.ADMINISTRADOR);
        SwingUtilities.invokeLater(() -> {
            JFrame f = new JFrame("Tipos de pruebas diagnósticas");
            f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            f.setContentPane(new PantallaTiposPrueba(
                    new TiposPruebaServiceHttp(url, usuario), Rol.ADMINISTRADOR));
            f.setSize(720, 420);
            f.setLocationRelativeTo(null);
            f.setVisible(true);
        });
    }
}
