package auditoria;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.Component;
import java.awt.Container;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;

import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

class PantallaAuditoriaAccesosTest {

    private final Usuario admin =
            new Usuario("admin", Rol.ADMINISTRADOR);
    private final Usuario medico =
            new Usuario("medico", Rol.MEDICO);

    private static AccesoClinico acceso(long id) {
        return new AccesoClinico(
                id,
                "medico",
                Rol.MEDICO.name(),
                LocalDateTime.of(2026, 12, 1, 10, 15, 30),
                "GET",
                "/pacientes",
                id,
                ResultadoAcceso.PERMITIDO);
    }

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

    private static JTable tabla(PantallaAuditoriaAccesos pantalla) {
        return (JTable) buscar(pantalla, "tablaAuditoria");
    }

    private static JButton boton(PantallaAuditoriaAccesos pantalla) {
        return (JButton) buscar(
                pantalla, "botonActualizarAuditoria");
    }

    private static String mensaje(PantallaAuditoriaAccesos pantalla) {
        return ((JLabel) buscar(
                pantalla, "mensajeAuditoria")).getText();
    }

    @Test
    void estaDisponibleSoloParaAdministrador() {
        assertTrue(PantallaAuditoriaAccesos.disponiblePara(admin));
        assertFalse(PantallaAuditoriaAccesos.disponiblePara(medico));
        assertFalse(PantallaAuditoriaAccesos.disponiblePara(null));
    }

    @Test
    void muestraRegistrosEnLaTabla() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            PantallaAuditoriaAccesos pantalla =
                    new PantallaAuditoriaAccesos(
                            usuario -> List.of(acceso(1), acceso(2)),
                            admin,
                            false);

            assertEquals(2, tabla(pantalla).getRowCount());
            assertEquals("01/12/2026 10:15:30",
                    tabla(pantalla).getValueAt(0, 0));
            assertEquals("medico",
                    tabla(pantalla).getValueAt(0, 1));
            assertEquals("/pacientes",
                    tabla(pantalla).getValueAt(0, 4));
            assertEquals(ResultadoAcceso.PERMITIDO,
                    tabla(pantalla).getValueAt(0, 6));
            assertEquals("2 acceso(s) registrado(s)",
                    mensaje(pantalla));
            assertFalse(tabla(pantalla).getModel()
                    .isCellEditable(0, 0));
        });
    }

    @Test
    void actualizarSustituyeRegistrosMostrados() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            AtomicInteger consultas = new AtomicInteger();
            AuditoriaAccesosService servicio = usuario ->
                    List.of(acceso(consultas.incrementAndGet()));
            PantallaAuditoriaAccesos pantalla =
                    new PantallaAuditoriaAccesos(
                            servicio, admin, false);

            boton(pantalla).doClick();

            assertEquals(2, consultas.get());
            assertEquals(1, tabla(pantalla).getRowCount());
            assertEquals(2L,
                    tabla(pantalla).getValueAt(0, 5));
        });
    }

    @Test
    void informaCuandoNoHayRegistros() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            PantallaAuditoriaAccesos pantalla =
                    new PantallaAuditoriaAccesos(
                            usuario -> List.of(), admin, false);
            assertEquals(0, tabla(pantalla).getRowCount());
            assertEquals("No hay accesos clínicos registrados",
                    mensaje(pantalla));
        });
    }

    @Test
    void impideConsultaSiNoEsAdministrador() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            AtomicInteger consultas = new AtomicInteger();
            PantallaAuditoriaAccesos pantalla =
                    new PantallaAuditoriaAccesos(
                            usuario -> {
                                consultas.incrementAndGet();
                                return List.of(acceso(1));
                            },
                            medico,
                            false);

            assertEquals(0, consultas.get());
            assertFalse(boton(pantalla).isEnabled());
            assertTrue(mensaje(pantalla)
                    .contains("Solo el administrador"));
        });
    }

    @Test
    void muestraErroresDelServicio() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            PantallaAuditoriaAccesos pantalla =
                    new PantallaAuditoriaAccesos(
                            usuario -> {
                                throw new SinPermisoException(
                                        "Acceso denegado");
                            },
                            admin,
                            false);
            assertTrue(mensaje(pantalla).contains("Acceso denegado"));
            assertEquals(0, tabla(pantalla).getRowCount());
        });
    }

    @Test
    void rechazaServicioNulo() {
        assertThrows(IllegalArgumentException.class,
                () -> new PantallaAuditoriaAccesos(null, admin));
    }
}
