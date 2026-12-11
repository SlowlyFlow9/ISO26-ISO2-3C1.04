package integracion;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.Component;
import java.awt.Container;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;

import paciente.Rol;
import paciente.ServicioNoDisponibleException;
import paciente.Usuario;

class PantallaSistemasHospitalariosTest {

    private final Usuario admin =
            new Usuario("admin", Rol.ADMINISTRADOR);
    private final Usuario medico =
            new Usuario("medico", Rol.MEDICO);

    private static Component buscar(
            Container contenedor, String nombre) {
        for (Component componente : contenedor.getComponents()) {
            if (nombre.equals(componente.getName())) {
                return componente;
            }
            if (componente instanceof Container hijo) {
                Component encontrado = buscar(hijo, nombre);
                if (encontrado != null) {
                    return encontrado;
                }
            }
        }
        return null;
    }

    private static JButton boton(
            PantallaSistemasHospitalarios pantalla, String nombre) {
        return (JButton) buscar(pantalla, nombre);
    }

    private static JTextField campo(
            PantallaSistemasHospitalarios pantalla, String nombre) {
        return (JTextField) buscar(pantalla, nombre);
    }

    private static JTable tabla(PantallaSistemasHospitalarios pantalla) {
        return (JTable) buscar(pantalla, "tabla");
    }

    private static JCheckBox activo(
            PantallaSistemasHospitalarios pantalla) {
        return (JCheckBox) buscar(pantalla, "activo");
    }

    private static String mensaje(
            PantallaSistemasHospitalarios pantalla) {
        return ((JLabel) buscar(pantalla, "mensaje")).getText();
    }

    private static void completarFormulario(
            PantallaSistemasHospitalarios pantalla,
            String nombre, String tipo, String url) {
        campo(pantalla, "nombre").setText(nombre);
        campo(pantalla, "tipo").setText(tipo);
        campo(pantalla, "url").setText(url);
    }

    @Test
    void disponibleSoloParaAdministrador() {
        assertTrue(PantallaSistemasHospitalarios.disponiblePara(admin));
        assertFalse(PantallaSistemasHospitalarios.disponiblePara(medico));
        assertFalse(PantallaSistemasHospitalarios.disponiblePara(null));
    }

    @Test
    void muestraCatalogoYEstados() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            PantallaSistemasHospitalarios pantalla =
                    new PantallaSistemasHospitalarios(
                            new SistemasHospitalariosServiceSimulado(),
                            admin);

            assertEquals(2, tabla(pantalla).getRowCount());
            assertEquals("HIS", tabla(pantalla).getValueAt(0, 2));
            assertEquals("Activo", tabla(pantalla).getValueAt(0, 4));
            assertFalse(tabla(pantalla).getModel()
                    .isCellEditable(0, 0));
            assertTrue(mensaje(pantalla).contains(
                    "2 sistema(s) configurado(s)"));
        });
    }

    @Test
    void permiteCrearConfiguracion() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            PantallaSistemasHospitalarios pantalla =
                    new PantallaSistemasHospitalarios(
                            new SistemasHospitalariosServiceSimulado(),
                            admin);

            boton(pantalla, "nuevo").doClick();
            completarFormulario(pantalla, "PACS nuevo", "PACS",
                    "https://pacs.example.org");
            boton(pantalla, "guardar").doClick();

            assertEquals(3, tabla(pantalla).getRowCount());
            assertEquals("PACS nuevo",
                    tabla(pantalla).getValueAt(2, 1));
            assertEquals("Activo",
                    tabla(pantalla).getValueAt(2, 4));
            assertTrue(mensaje(pantalla).contains(
                    "creada correctamente"));
        });
    }

    @Test
    void permiteModificarDatosYDesactivar() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            PantallaSistemasHospitalarios pantalla =
                    new PantallaSistemasHospitalarios(
                            new SistemasHospitalariosServiceSimulado(),
                            admin);

            tabla(pantalla).setRowSelectionInterval(0, 0);
            completarFormulario(pantalla, "HIS actualizado", "HIS",
                    "https://his.example.org");
            activo(pantalla).setSelected(false);
            boton(pantalla, "guardar").doClick();

            assertEquals("HIS actualizado",
                    tabla(pantalla).getValueAt(0, 1));
            assertEquals("Inactivo",
                    tabla(pantalla).getValueAt(0, 4));
            assertTrue(mensaje(pantalla).contains(
                    "modificada correctamente"));
        });
    }

    @Test
    void permiteReactivarConfiguracion() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            SistemasHospitalariosServiceSimulado servicio =
                    new SistemasHospitalariosServiceSimulado();
            PantallaSistemasHospitalarios pantalla =
                    new PantallaSistemasHospitalarios(servicio, admin);
            tabla(pantalla).setRowSelectionInterval(0, 0);
            activo(pantalla).setSelected(false);
            boton(pantalla, "guardar").doClick();
            tabla(pantalla).setRowSelectionInterval(0, 0);
            activo(pantalla).setSelected(true);
            boton(pantalla, "guardar").doClick();

            assertEquals("Activo", tabla(pantalla).getValueAt(0, 4));
        });
    }

    @Test
    void actualizaListadoYValidaUrl() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            PantallaSistemasHospitalarios pantalla =
                    new PantallaSistemasHospitalarios(
                            new SistemasHospitalariosServiceSimulado(),
                            admin);
            boton(pantalla, "actualizar").doClick();
            assertEquals(2, tabla(pantalla).getRowCount());

            boton(pantalla, "nuevo").doClick();
            completarFormulario(pantalla, "PACS", "PACS",
                    "ftp://pacs.example.org");
            boton(pantalla, "guardar").doClick();

            assertEquals(2, tabla(pantalla).getRowCount());
            assertTrue(mensaje(pantalla).contains(
                    "La URL debe ser absoluta"));
        });
    }

    @Test
    void informaCatalogoVacio() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            SistemasHospitalariosService servicio =
                    new SistemasHospitalariosServiceSimulado() {
                        @Override
                        public java.util.List<SistemaHospitalario> listar(
                                Usuario usuario) {
                            return java.util.List.of();
                        }
                    };
            PantallaSistemasHospitalarios pantalla =
                    new PantallaSistemasHospitalarios(servicio, admin);
            assertEquals(0, tabla(pantalla).getRowCount());
            assertEquals(
                    "No hay sistemas hospitalarios configurados",
                    mensaje(pantalla));
        });
    }

    @Test
    void impideAccesoAMedico() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            PantallaSistemasHospitalarios pantalla =
                    new PantallaSistemasHospitalarios(
                            new SistemasHospitalariosServiceSimulado(),
                            medico);

            assertNull(buscar(pantalla, "guardar"));
            assertTrue(mensaje(pantalla).contains(
                    "Solo el administrador"));
        });
    }

    @Test
    void muestraErrorDelServicio() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            SistemasHospitalariosService servicio =
                    new SistemasHospitalariosServiceSimulado() {
                        @Override
                        public java.util.List<SistemaHospitalario> listar(
                                Usuario usuario) {
                            throw new ServicioNoDisponibleException(
                                    "Servidor no disponible");
                        }
                    };
            PantallaSistemasHospitalarios pantalla =
                    new PantallaSistemasHospitalarios(servicio, admin);
            assertTrue(mensaje(pantalla).contains(
                    "Servidor no disponible"));
        });
    }

    @Test
    void rechazaServicioNulo() {
        assertThrows(IllegalArgumentException.class,
                () -> new PantallaSistemasHospitalarios(null, admin));
    }
}
