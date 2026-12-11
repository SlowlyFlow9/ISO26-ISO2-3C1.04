package rol;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.Component;
import java.awt.Container;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;

import paciente.Rol;
import paciente.ServicioNoDisponibleException;
import paciente.Usuario;

class PantallaRolesTest {

    private final Usuario admin =
            new Usuario("admin", Rol.ADMINISTRADOR);

    private final Usuario medico =
            new Usuario("medico", Rol.MEDICO);

    // Busca los componentes por su nombre.
    private Component buscar(Container contenedor, String nombre) {

        for (Component componente : contenedor.getComponents()) {

            if (nombre.equals(componente.getName())) {
                return componente;
            }

            if (componente instanceof Container hijo) {

                Component resultado = buscar(hijo, nombre);

                if (resultado != null) {
                    return resultado;
                }
            }
        }

        return null;
    }

    private JButton boton(PantallaRoles pantalla, String nombre) {

        return (JButton) buscar(pantalla, nombre);
    }

    private JTextField campo(
            PantallaRoles pantalla, String nombre) {

        return (JTextField) buscar(pantalla, nombre);
    }

    private JTable tabla(PantallaRoles pantalla) {

        return (JTable) buscar(pantalla, "tabla");
    }

    private String mensaje(PantallaRoles pantalla) {

        return ((JLabel) buscar(pantalla, "mensaje")).getText();
    }

    private void crearRol(PantallaRoles pantalla) {

        campo(pantalla, "nombre").setText("Supervisor");

        campo(pantalla, "descripcion")
                .setText("Supervisión");

        boton(pantalla, "guardar").doClick();
    }

    @Test
    void disponibleSoloParaAdministrador() {

        assertTrue(PantallaRoles.disponiblePara(admin));
        assertFalse(PantallaRoles.disponiblePara(medico));
        assertFalse(PantallaRoles.disponiblePara(null));
    }

    @Test
    void muestraLosRolesBasicos() throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            PantallaRoles pantalla = new PantallaRoles(
                    new RolesServiceSimulado(), admin, rol -> true);

            assertEquals(4, tabla(pantalla).getRowCount());

            assertFalse(boton(pantalla, "desactivar").isEnabled());

            assertFalse(tabla(pantalla).getModel()
                    .isCellEditable(0, 0));
        });
    }

    @Test
    void permiteCrearRol() throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            PantallaRoles pantalla = new PantallaRoles(
                    new RolesServiceSimulado(), admin, rol -> true);

            crearRol(pantalla);

            assertEquals(5, tabla(pantalla).getRowCount());

            assertEquals("Supervisor",
                    tabla(pantalla).getValueAt(4, 1));

            assertTrue(mensaje(pantalla).contains(
                    "Rol creado correctamente"));
        });
    }

    @Test
    void permiteModificarRol() throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            PantallaRoles pantalla = new PantallaRoles(
                    new RolesServiceSimulado(), admin, rol -> true);

            crearRol(pantalla);

            tabla(pantalla).setRowSelectionInterval(4, 4);

            assertEquals("Supervisor",
                    campo(pantalla, "nombre").getText());

            campo(pantalla, "nombre").setText("Gestor");

            boton(pantalla, "guardar").doClick();

            assertEquals("Gestor",
                    tabla(pantalla).getValueAt(4, 1));

            assertTrue(mensaje(pantalla).contains(
                    "Rol modificado correctamente"));
        });
    }

    @Test
    void permiteDesactivarRol() throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            PantallaRoles pantalla = new PantallaRoles(
                    new RolesServiceSimulado(), admin, rol -> true);

            crearRol(pantalla);

            tabla(pantalla).setRowSelectionInterval(4, 4);

            boton(pantalla, "desactivar").doClick();

            assertEquals("Inactivo",
                    tabla(pantalla).getValueAt(4, 4));

            assertTrue(mensaje(pantalla).contains(
                    "Rol desactivado correctamente"));

            tabla(pantalla).setRowSelectionInterval(4, 4);

            assertFalse(boton(pantalla, "desactivar").isEnabled());
        });
    }

    @Test
    void cancelaDesactivacion() throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            PantallaRoles pantalla = new PantallaRoles(
                    new RolesServiceSimulado(), admin, rol -> false);

            crearRol(pantalla);

            tabla(pantalla).setRowSelectionInterval(4, 4);

            boton(pantalla, "desactivar").doClick();

            assertEquals("Activo",
                    tabla(pantalla).getValueAt(4, 4));
        });
    }

    @Test
    void protegeLosRolesBasicos() throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            PantallaRoles pantalla = new PantallaRoles(
                    new RolesServiceSimulado(), admin, rol -> true);

            tabla(pantalla).setRowSelectionInterval(0, 0);

            assertFalse(boton(pantalla, "guardar").isEnabled());

            assertFalse(boton(pantalla, "desactivar").isEnabled());

            assertFalse(campo(pantalla, "nombre").isEditable());

            boton(pantalla, "nuevo").doClick();

            assertTrue(boton(pantalla, "guardar").isEnabled());

            assertTrue(campo(pantalla, "nombre").isEditable());

            assertEquals("", campo(pantalla, "nombre").getText());
        });
    }

    @Test
    void validaNombreObligatorio() throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            PantallaRoles pantalla = new PantallaRoles(
                    new RolesServiceSimulado(), admin, rol -> true);

            boton(pantalla, "guardar").doClick();

            assertTrue(mensaje(pantalla).contains(
                    "El nombre es obligatorio"));

            assertEquals(4, tabla(pantalla).getRowCount());
        });
    }

    @Test
    void muestraErrorDeNombreDuplicado() throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            PantallaRoles pantalla = new PantallaRoles(
                    new RolesServiceSimulado(), admin, rol -> true);

            crearRol(pantalla);
            crearRol(pantalla);

            assertTrue(mensaje(pantalla).contains(
                    "Ya existe un rol con ese nombre"));

            assertEquals(5, tabla(pantalla).getRowCount());
        });
    }

    @Test
    void permiteActualizarListado() throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            PantallaRoles pantalla = new PantallaRoles(
                    new RolesServiceSimulado(), admin, rol -> true);

            boton(pantalla, "actualizar").doClick();

            assertEquals(4, tabla(pantalla).getRowCount());
        });
    }

    @Test
    void impideAccesoAlMedico() throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            PantallaRoles pantalla = new PantallaRoles(
                    new RolesServiceSimulado(), medico);

            assertNull(buscar(pantalla, "guardar"));

            assertTrue(mensaje(pantalla).contains(
                    "Solo el administrador"));
        });
    }

    @Test
    void muestraErrorDeComunicacion() throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            RolesService servicio = new RolesServiceSimulado() {

                @Override
                public java.util.List<RolSistema> listar(
                        Usuario usuario) {

                    throw new ServicioNoDisponibleException(
                            "Servidor no disponible");
                }
            };

            PantallaRoles pantalla = new PantallaRoles(
                    servicio, admin, rol -> true);

            assertTrue(mensaje(pantalla).contains(
                    "Servidor no disponible"));
        });
    }

    @Test
    void rechazaServicioNulo() {

        assertThrows(IllegalArgumentException.class,
                () -> new PantallaRoles(null, admin));
    }
}