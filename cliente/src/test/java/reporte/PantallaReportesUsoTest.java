package reporte;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.Component;
import java.awt.Container;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;

import paciente.Rol;
import paciente.ServicioNoDisponibleException;
import paciente.Usuario;

class PantallaReportesUsoTest {

    private final Usuario admin =
            new Usuario("admin", Rol.ADMINISTRADOR);

    private final Usuario medico =
            new Usuario("medico", Rol.MEDICO);

    private ReportesUsoService crearServicio() {

        return new ReportesUsoServiceSimulado(
                List.of(
                    new ActividadDiaria(
                            "2026-12-01", 3, 0, 2),
                    new ActividadDiaria(
                            "2026-12-03", 2, 1, 1)
                ));
    }

    // Busca los componentes de la interfaz por su nombre.
    private Component buscar(
            Container contenedor, String nombre) {

        for (Component componente :
                contenedor.getComponents()) {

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

    private JTextField campo(
            PantallaReportesUso pantalla, String nombre) {

        return (JTextField) buscar(pantalla, nombre);
    }

    private JButton boton(PantallaReportesUso pantalla) {

        return (JButton) buscar(pantalla, "generar");
    }

    private JTable tabla(PantallaReportesUso pantalla) {

        return (JTable) buscar(pantalla, "tabla");
    }

    private String texto(
            PantallaReportesUso pantalla, String nombre) {

        return ((JLabel) buscar(pantalla, nombre)).getText();
    }

    private void generar(
            PantallaReportesUso pantalla,
            String desde,
            String hasta) {

        campo(pantalla, "desde").setText(desde);

        campo(pantalla, "hasta").setText(hasta);

        boton(pantalla).doClick();
    }

    @Test
    void disponibleSoloParaAdministrador() {

        assertTrue(
                PantallaReportesUso.disponiblePara(admin));

        assertFalse(
                PantallaReportesUso.disponiblePara(medico));

        assertFalse(
                PantallaReportesUso.disponiblePara(null));
    }

    @Test
    void construyePantallaCorrectamente()
            throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            PantallaReportesUso pantalla =
                    new PantallaReportesUso(
                            crearServicio(), admin);

            assertNotNull(campo(pantalla, "desde"));
            assertNotNull(campo(pantalla, "hasta"));
            assertNotNull(boton(pantalla));
            assertNotNull(tabla(pantalla));

            assertEquals(0, tabla(pantalla).getRowCount());

            assertEquals("0",
                    texto(pantalla, "solicitudes"));

            assertFalse(tabla(pantalla).getModel()
                    .isCellEditable(0, 0));
        });
    }

    @Test
    void generaReporteYMuestraTotales()
            throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            PantallaReportesUso pantalla =
                    new PantallaReportesUso(
                            crearServicio(), admin);

            generar(pantalla,
                    "2026-12-01", "2026-12-03");

            assertEquals("5",
                    texto(pantalla, "solicitudes"));

            assertEquals("1",
                    texto(pantalla, "anulaciones"));

            assertEquals("3",
                    texto(pantalla, "informes"));

            assertEquals(2,
                    tabla(pantalla).getRowCount());

            assertTrue(texto(pantalla, "mensaje")
                    .contains("Reporte generado correctamente"));
        });
    }

    @Test
    void muestraDetalleDeActividad()
            throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            PantallaReportesUso pantalla =
                    new PantallaReportesUso(
                            crearServicio(), admin);

            generar(pantalla,
                    "2026-12-01", "2026-12-03");

            assertEquals("2026-12-01",
                    tabla(pantalla).getValueAt(0, 0));

            assertEquals(3L,
                    tabla(pantalla).getValueAt(0, 1));

            assertEquals(0L,
                    tabla(pantalla).getValueAt(0, 2));

            assertEquals(2L,
                    tabla(pantalla).getValueAt(0, 3));

            assertEquals("2026-12-03",
                    tabla(pantalla).getValueAt(1, 0));
        });
    }

    @Test
    void informaCuandoNoExisteActividad()
            throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            PantallaReportesUso pantalla =
                    new PantallaReportesUso(
                            crearServicio(), admin);

            generar(pantalla,
                    "2026-12-10", "2026-12-12");

            assertEquals(0,
                    tabla(pantalla).getRowCount());

            assertEquals("0",
                    texto(pantalla, "solicitudes"));

            assertEquals("0",
                    texto(pantalla, "anulaciones"));

            assertEquals("0",
                    texto(pantalla, "informes"));

            assertTrue(texto(pantalla, "mensaje")
                    .contains("No existe actividad"));
        });
    }

    @Test
    void validaFechasObligatorias()
            throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            PantallaReportesUso pantalla =
                    new PantallaReportesUso(
                            crearServicio(), admin);

            generar(pantalla, "", "2026-12-03");

            assertTrue(texto(pantalla, "mensaje")
                    .contains("Las dos fechas son obligatorias"));
        });
    }

    @Test
    void validaFormatoDeFecha()
            throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            PantallaReportesUso pantalla =
                    new PantallaReportesUso(
                            crearServicio(), admin);

            generar(pantalla,
                    "fecha incorrecta", "2026-12-03");

            assertTrue(texto(pantalla, "mensaje")
                    .contains("formato AAAA-MM-DD"));
        });
    }

    @Test
    void validaIntervaloInvertido()
            throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            PantallaReportesUso pantalla =
                    new PantallaReportesUso(
                            crearServicio(), admin);

            generar(pantalla,
                    "2026-12-03", "2026-12-01");

            assertTrue(texto(pantalla, "mensaje")
                    .contains("La fecha inicial no puede ser posterior"));
        });
    }

    @Test
    void sustituyeResultadosDelReporteAnterior()
            throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            PantallaReportesUso pantalla =
                    new PantallaReportesUso(
                            crearServicio(), admin);

            generar(pantalla,
                    "2026-12-01", "2026-12-03");

            assertEquals(2,
                    tabla(pantalla).getRowCount());

            generar(pantalla,
                    "2026-12-03", "2026-12-03");

            assertEquals(1,
                    tabla(pantalla).getRowCount());

            assertEquals("2",
                    texto(pantalla, "solicitudes"));

            generar(pantalla, "", "2026-12-03");

            assertEquals(0,
                    tabla(pantalla).getRowCount());

            assertEquals("0",
                    texto(pantalla, "solicitudes"));
        });
    }

    @Test
    void impideAccesoAlMedico()
            throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            PantallaReportesUso pantalla =
                    new PantallaReportesUso(
                            crearServicio(), medico);

            assertNull(buscar(pantalla, "generar"));

            assertTrue(texto(pantalla, "mensaje")
                    .contains("Solo el administrador"));
        });
    }

    @Test
    void muestraErrorDeComunicacion()
            throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            ReportesUsoService servicio =
                    (usuario, desde, hasta) -> {

                throw new ServicioNoDisponibleException(
                        "Servidor no disponible");
            };

            PantallaReportesUso pantalla =
                    new PantallaReportesUso(servicio, admin);

            generar(pantalla,
                    "2026-12-01", "2026-12-03");

            assertTrue(texto(pantalla, "mensaje")
                    .contains("Servidor no disponible"));

            assertEquals(0,
                    tabla(pantalla).getRowCount());
        });
    }

    @Test
    void muestraErrorSiNoRecibeReporte()
            throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            ReportesUsoService servicio =
                    (usuario, desde, hasta) -> null;

            PantallaReportesUso pantalla =
                    new PantallaReportesUso(servicio, admin);

            generar(pantalla,
                    "2026-12-01", "2026-12-03");

            assertTrue(texto(pantalla, "mensaje")
                    .contains("No se ha recibido ningún reporte"));
        });
    }

    @Test
    void rechazaServicioNulo() {

        assertThrows(IllegalArgumentException.class,
                () -> new PantallaReportesUso(null, admin));
    }
}