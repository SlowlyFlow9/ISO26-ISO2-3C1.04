package reporte;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.Component;
import java.awt.Container;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;

import paciente.Rol;
import paciente.ServicioNoDisponibleException;
import paciente.SinPermisoException;
import paciente.Usuario;

class PantallaCancelacionesTest {

    private final Usuario administrativo =
            new Usuario(
                    "aitana", Rol.PERSONAL_ADMINISTRATIVO);

    private static class ServicioFalso
            implements CancelacionesService {

        int consultas;

        LocalDate desdeRecibida;
        LocalDate hastaRecibida;

        boolean vacio;
        boolean sinPermiso;
        boolean fallo;
        boolean devolverNulo;

        @Override
        public InformeCancelaciones generar(
                Usuario usuario,
                LocalDate desde,
                LocalDate hasta)
                throws SinPermisoException {

            consultas++;

            desdeRecibida = desde;
            hastaRecibida = hasta;

            if (sinPermiso) {

                throw new SinPermisoException(
                        "Acceso denegado");
            }

            if (fallo) {

                throw new ServicioNoDisponibleException(
                        "Servidor no disponible");
            }

            if (devolverNulo) {
                return null;
            }

            if (vacio) {

                return new InformeCancelaciones(
                        desde.toString(),
                        hasta.toString(),
                        0,
                        List.of());
            }

            return new InformeCancelaciones(
                    desde.toString(),
                    hasta.toString(),
                    3,
                    List.of(
                        new InformeCancelaciones.CancelacionesDia(
                                desde.toString(), 3)));
        }
    }

    private static Component buscar(
            Component componente, String nombre) {

        if (nombre.equals(componente.getName())) {
            return componente;
        }

        if (componente instanceof Container contenedor) {

            for (Component hijo : contenedor.getComponents()) {

                Component encontrado = buscar(hijo, nombre);

                if (encontrado != null) {
                    return encontrado;
                }
            }
        }

        return null;
    }

    private static JTextField campo(
            PantallaCancelaciones pantalla,
            String nombre) {

        return (JTextField) buscar(pantalla, nombre);
    }

    private static JLabel etiqueta(
            PantallaCancelaciones pantalla,
            String nombre) {

        return (JLabel) buscar(pantalla, nombre);
    }

    private static JButton boton(
            PantallaCancelaciones pantalla) {

        return (JButton) buscar(pantalla, "generar");
    }

    private static JTable tabla(
            PantallaCancelaciones pantalla) {

        return (JTable) buscar(
                pantalla, "tablaCancelaciones");
    }

    private static void establecerFechas(
            PantallaCancelaciones pantalla) {

        campo(pantalla, "desde").setText("2026-12-01");
        campo(pantalla, "hasta").setText("2026-12-09");
    }

    @Test
    void permiteAccesoAdministrativo() throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            PantallaCancelaciones pantalla =
                    new PantallaCancelaciones(
                            new ServicioFalso(),
                            administrativo, false);

            assertNotNull(boton(pantalla));

            assertNotNull(tabla(pantalla));

            assertTrue(
                    PantallaCancelaciones.disponiblePara(
                            administrativo));
        });
    }

    @Test
    void rechazaUsuarioNulo() throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            PantallaCancelaciones pantalla =
                    new PantallaCancelaciones(
                            new ServicioFalso(), null, false);

            assertNull(boton(pantalla));

            assertTrue(
                    etiqueta(pantalla, "mensaje")
                            .getText()
                            .contains("Personal Administrativo"));
        });
    }

    @Test
    void rechazaServicioNulo() {

        assertThrows(IllegalArgumentException.class,
                () -> new PantallaCancelaciones(
                        null, administrativo));
    }

    @Test
    void generaYVisualizaInforme() throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            ServicioFalso servicio = new ServicioFalso();

            PantallaCancelaciones pantalla =
                    new PantallaCancelaciones(
                            servicio, administrativo, false);

            establecerFechas(pantalla);

            boton(pantalla).doClick();

            assertEquals(1, servicio.consultas);

            assertEquals(
                    LocalDate.of(2026, 12, 1),
                    servicio.desdeRecibida);

            assertEquals(
                    LocalDate.of(2026, 12, 9),
                    servicio.hastaRecibida);

            assertEquals(1, tabla(pantalla).getRowCount());

            assertEquals("2026-12-01",
                    tabla(pantalla).getValueAt(0, 0));

            assertEquals(3L,
                    tabla(pantalla).getValueAt(0, 1));

            assertEquals("Total de cancelaciones: 3",
                    etiqueta(pantalla, "totalCancelaciones")
                            .getText());

            assertTrue(boton(pantalla).isEnabled());
        });
    }

    @Test
    void muestraMensajeSinCancelaciones() throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            ServicioFalso servicio = new ServicioFalso();

            servicio.vacio = true;

            PantallaCancelaciones pantalla =
                    new PantallaCancelaciones(
                            servicio, administrativo, false);

            establecerFechas(pantalla);

            boton(pantalla).doClick();

            assertEquals(0, tabla(pantalla).getRowCount());

            assertTrue(
                    etiqueta(pantalla, "mensaje")
                            .getText()
                            .contains("No hay cancelaciones"));
        });
    }

    @Test
    void rechazaFechaVacia() throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            ServicioFalso servicio = new ServicioFalso();

            PantallaCancelaciones pantalla =
                    new PantallaCancelaciones(
                            servicio, administrativo, false);

            establecerFechas(pantalla);

            campo(pantalla, "desde").setText("");

            boton(pantalla).doClick();

            assertEquals(0, servicio.consultas);

            assertTrue(
                    etiqueta(pantalla, "mensaje")
                            .getText().contains("obligatorias"));
        });
    }

    @Test
    void rechazaFormatoDeFechaIncorrecto() throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            ServicioFalso servicio = new ServicioFalso();

            PantallaCancelaciones pantalla =
                    new PantallaCancelaciones(
                            servicio, administrativo, false);

            establecerFechas(pantalla);

            campo(pantalla, "desde").setText("01/12/2026");

            boton(pantalla).doClick();

            assertEquals(0, servicio.consultas);

            assertTrue(
                    etiqueta(pantalla, "mensaje")
                            .getText().contains("AAAA-MM-DD"));
        });
    }

    @Test
    void rechazaPeriodoInvertido() throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            ServicioFalso servicio = new ServicioFalso();

            PantallaCancelaciones pantalla =
                    new PantallaCancelaciones(
                            servicio, administrativo, false);

            establecerFechas(pantalla);

            campo(pantalla, "desde").setText("2026-12-30");

            boton(pantalla).doClick();

            assertEquals(0, servicio.consultas);

            assertTrue(
                    etiqueta(pantalla, "mensaje")
                            .getText().contains("posterior"));
        });
    }

    @Test
    void muestraErrorDePermisos() throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            ServicioFalso servicio = new ServicioFalso();

            servicio.sinPermiso = true;

            PantallaCancelaciones pantalla =
                    new PantallaCancelaciones(
                            servicio, administrativo, false);

            establecerFechas(pantalla);

            boton(pantalla).doClick();

            assertTrue(
                    etiqueta(pantalla, "mensaje")
                            .getText().contains("Acceso denegado"));

            assertTrue(boton(pantalla).isEnabled());
        });
    }

    @Test
    void muestraErrorDeComunicacion() throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            ServicioFalso servicio = new ServicioFalso();

            servicio.fallo = true;

            PantallaCancelaciones pantalla =
                    new PantallaCancelaciones(
                            servicio, administrativo, false);

            establecerFechas(pantalla);

            boton(pantalla).doClick();

            assertTrue(
                    etiqueta(pantalla, "mensaje")
                            .getText()
                            .contains("Servidor no disponible"));

            assertTrue(boton(pantalla).isEnabled());
        });
    }

    @Test
    void muestraErrorSiNoRecibeInforme() throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            ServicioFalso servicio = new ServicioFalso();

            servicio.devolverNulo = true;

            PantallaCancelaciones pantalla =
                    new PantallaCancelaciones(
                            servicio, administrativo, false);

            establecerFechas(pantalla);

            boton(pantalla).doClick();

            assertTrue(
                    etiqueta(pantalla, "mensaje")
                            .getText()
                            .contains("No se ha recibido"));
        });
    }

    @Test
    void limpiaResultadosAnteriores() throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            ServicioFalso servicio = new ServicioFalso();

            PantallaCancelaciones pantalla =
                    new PantallaCancelaciones(
                            servicio, administrativo, false);

            establecerFechas(pantalla);

            boton(pantalla).doClick();

            assertEquals(1, tabla(pantalla).getRowCount());

            servicio.vacio = true;

            boton(pantalla).doClick();

            assertEquals(0, tabla(pantalla).getRowCount());

            assertEquals("Total de cancelaciones: 0",
                    etiqueta(pantalla, "totalCancelaciones")
                            .getText());
        });
    }

    @Test
    void tablaNoEsEditable() throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            PantallaCancelaciones pantalla =
                    new PantallaCancelaciones(
                            new ServicioFalso(),
                            administrativo, false);

            establecerFechas(pantalla);

            boton(pantalla).doClick();

            assertFalse(
                    tabla(pantalla).isCellEditable(0, 0));
        });
    }

    @Test
    void generaInformeSinBloquearInterfaz() throws Exception {

        CountDownLatch iniciada = new CountDownLatch(1);
        CountDownLatch continuar = new CountDownLatch(1);
        CountDownLatch finalizada = new CountDownLatch(1);

        AtomicBoolean ejecutadaEnEdt = new AtomicBoolean(true);

        CancelacionesService servicio = (usuario, desde, hasta) -> {

            ejecutadaEnEdt.set(
                    SwingUtilities.isEventDispatchThread());

            iniciada.countDown();

            try {

                continuar.await(5, TimeUnit.SECONDS);

            } catch (InterruptedException e) {

                Thread.currentThread().interrupt();

                throw new ServicioNoDisponibleException(
                        "Consulta interrumpida", e);
            }

            return new InformeCancelaciones(
                    desde.toString(),
                    hasta.toString(),
                    0,
                    List.of());
        };

        PantallaCancelaciones[] pantalla =
                new PantallaCancelaciones[1];

        try {

            SwingUtilities.invokeAndWait(() -> {

                pantalla[0] = new PantallaCancelaciones(
                        servicio, administrativo);

                establecerFechas(pantalla[0]);

                boton(pantalla[0]).addPropertyChangeListener(
                        "enabled", evento -> {

                            if (Boolean.TRUE.equals(
                                    evento.getNewValue())) {

                                finalizada.countDown();
                            }
                        });

                boton(pantalla[0]).doClick();
            });

            assertTrue(iniciada.await(5, TimeUnit.SECONDS));

            assertFalse(ejecutadaEnEdt.get());

            SwingUtilities.invokeAndWait(() -> {

                assertFalse(boton(pantalla[0]).isEnabled());
            });

            continuar.countDown();

            assertTrue(finalizada.await(5, TimeUnit.SECONDS));

            SwingUtilities.invokeAndWait(() -> {

                assertTrue(boton(pantalla[0]).isEnabled());

                assertTrue(
                        etiqueta(pantalla[0], "mensaje")
                                .getText()
                                .contains("No hay cancelaciones"));
            });

        } finally {

            continuar.countDown();
        }
    }
}