package solicitud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

class PantallaEstadisticasSolicitudesTest {

    private static final Usuario MEDICO =
            new Usuario("medico", Rol.MEDICO, 7L);

    private static EstadisticasSolicitudes resultadoConDatos() {
        return new EstadisticasSolicitudes(
                3,
                List.of(
                        new EstadisticasSolicitudes.ConteoEstado(
                                EstadoSolicitud.PENDIENTE_CITACION, 2),
                        new EstadisticasSolicitudes.ConteoEstado(
                                EstadoSolicitud.ANULADA, 1)),
                List.of(new EstadisticasSolicitudes.ConteoTipoPrueba(5, 3)),
                List.of(
                        new EstadisticasSolicitudes.ConteoPrioridad(
                                Prioridad.URGENTE, 2),
                        new EstadisticasSolicitudes.ConteoPrioridad(
                                Prioridad.ORDINARIA, 1)));
    }

    private static EstadisticasSolicitudes vacio() {
        return new EstadisticasSolicitudes(0, List.of(), List.of(), List.of());
    }

    private static Component buscar(Container raiz, String nombre) {
        for (Component hijo : raiz.getComponents()) {
            if (nombre.equals(hijo.getName())) {
                return hijo;
            }
            if (hijo instanceof Container contenedor) {
                Component encontrado = buscar(contenedor, nombre);
                if (encontrado != null) {
                    return encontrado;
                }
            }
        }
        return null;
    }

    private static PantallaEstadisticasSolicitudes crear(
            EstadisticasSolicitudesService servicio,
            Usuario usuario) throws Exception {
        PantallaEstadisticasSolicitudes[] pantalla =
                new PantallaEstadisticasSolicitudes[1];
        SwingUtilities.invokeAndWait(() ->
                pantalla[0] = new PantallaEstadisticasSolicitudes(
                        servicio, usuario));
        return pantalla[0];
    }

    private static void consultar(
            PantallaEstadisticasSolicitudes pantalla,
            String desde,
            String hasta) {
        ((JTextField) buscar(pantalla, "desde")).setText(desde);
        ((JTextField) buscar(pantalla, "hasta")).setText(hasta);
        ((JButton) buscar(pantalla, "consultar")).doClick();
    }

    private static String mensaje(
            PantallaEstadisticasSolicitudes pantalla) {
        return ((JLabel) buscar(pantalla, "mensaje")).getText();
    }

    @Test
    void muestraLasAgrupacionesYElTotal() throws Exception {
        PantallaEstadisticasSolicitudes pantalla = crear(
                (usuario, desde, hasta) -> resultadoConDatos(), MEDICO);

        SwingUtilities.invokeAndWait(() ->
                consultar(pantalla, "", ""));

        JTable estados = (JTable) buscar(pantalla, "tablaEstado");
        JTable tipos = (JTable) buscar(pantalla, "tablaTipoPrueba");
        JTable prioridades = (JTable) buscar(pantalla, "tablaPrioridad");

        assertEquals("3",
                ((JLabel) buscar(pantalla, "totalSolicitudes")).getText());
        assertEquals(2, estados.getRowCount());
        assertEquals("Pendiente de citación", estados.getValueAt(0, 0));
        assertEquals(2L, estados.getValueAt(0, 1));
        assertEquals(1, tipos.getRowCount());
        assertEquals(5L, tipos.getValueAt(0, 0));
        assertEquals(3L, tipos.getValueAt(0, 1));
        assertEquals(2, prioridades.getRowCount());
        assertEquals("Urgente", prioridades.getValueAt(0, 0));
        assertFalse(estados.isCellEditable(0, 0));
        assertTrue(mensaje(pantalla).contains("consultadas correctamente"));
    }

    @Test
    void permiteConsultarSinPeriodoYEnviaAmbasFechasComoNulas()
            throws Exception {
        AtomicBoolean fechasNulas = new AtomicBoolean();
        PantallaEstadisticasSolicitudes pantalla = crear(
                (usuario, desde, hasta) -> {
                    fechasNulas.set(desde == null && hasta == null);
                    return resultadoConDatos();
                }, MEDICO);

        SwingUtilities.invokeAndWait(() -> consultar(pantalla, "", ""));

        assertTrue(fechasNulas.get());
    }

    @Test
    void validaPeriodoParcialFormatoEIntervaloInvertido()
            throws Exception {
        AtomicBoolean llamada = new AtomicBoolean();
        PantallaEstadisticasSolicitudes pantalla = crear(
                (usuario, desde, hasta) -> {
                    llamada.set(true);
                    return resultadoConDatos();
                }, MEDICO);

        SwingUtilities.invokeAndWait(() ->
                consultar(pantalla, "2026-12-01", ""));
        assertTrue(mensaje(pantalla).contains("ambas fechas"));
        assertFalse(llamada.get());

        SwingUtilities.invokeAndWait(() ->
                consultar(pantalla, "fecha", "2026-12-03"));
        assertTrue(mensaje(pantalla).contains("formato AAAA-MM-DD"));

        SwingUtilities.invokeAndWait(() ->
                consultar(pantalla, "2026-12-03", "2026-12-01"));
        assertTrue(mensaje(pantalla).contains("posterior"));
    }

    @Test
    void muestraEstadoSinSolicitudes() throws Exception {
        PantallaEstadisticasSolicitudes pantalla = crear(
                (usuario, desde, hasta) -> vacio(), MEDICO);

        SwingUtilities.invokeAndWait(() ->
                consultar(pantalla, "", ""));

        assertEquals("0",
                ((JLabel) buscar(pantalla, "totalSolicitudes")).getText());
        assertEquals(0,
                ((JTable) buscar(pantalla, "tablaEstado")).getRowCount());
        assertTrue(mensaje(pantalla).contains("No existen solicitudes"));
    }

    @Test
    void muestraErroresDeServicioYLimpiaResultadosAnteriores()
            throws Exception {
        AtomicBoolean fallar = new AtomicBoolean();
        PantallaEstadisticasSolicitudes pantalla = crear(
                (usuario, desde, hasta) -> {
                    if (fallar.get()) {
                        throw new ServicioNoDisponibleException(
                                "Servidor no disponible");
                    }
                    return resultadoConDatos();
                }, MEDICO);

        SwingUtilities.invokeAndWait(() ->
                consultar(pantalla, "", ""));
        assertEquals("3",
                ((JLabel) buscar(pantalla, "totalSolicitudes")).getText());

        fallar.set(true);
        SwingUtilities.invokeAndWait(() ->
                consultar(pantalla, "", ""));
        assertEquals("0",
                ((JLabel) buscar(pantalla, "totalSolicitudes")).getText());
        assertTrue(mensaje(pantalla).contains("Servidor no disponible"));
    }

    @Test
    void noPermiteAccesoSinMedicoIdentificado() throws Exception {
        AtomicBoolean llamada = new AtomicBoolean();
        PantallaEstadisticasSolicitudes pantalla = crear(
                (usuario, desde, hasta) -> {
                    llamada.set(true);
                    return resultadoConDatos();
                },
                new Usuario("medico", Rol.MEDICO));

        assertNull(buscar(pantalla, "consultar"));
        assertTrue(mensaje(pantalla).contains("Solo un médico"));
        assertFalse(llamada.get());
        assertFalse(PantallaEstadisticasSolicitudes.disponiblePara(null));
    }

    @Test
    void exigeServicio() {
        assertThrows(IllegalArgumentException.class,
                () -> new PantallaEstadisticasSolicitudes(null, MEDICO));
    }

    @Test
    void muestraEstadoDeCargaYDeshabilitaElFormularioAsincrono()
            throws Exception {
        CountDownLatch iniciada = new CountDownLatch(1);
        CountDownLatch liberar = new CountDownLatch(1);
        EstadisticasSolicitudesService servicio =
                (usuario, desde, hasta) -> {
                    iniciada.countDown();
                    try {
                        if (!liberar.await(3, TimeUnit.SECONDS)) {
                            throw new ServicioNoDisponibleException(
                                    "Tiempo de espera agotado");
                        }
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        throw new ServicioNoDisponibleException(
                                "La consulta de prueba fue interrumpida", e);
                    }
                    return resultadoConDatos();
                };
        PantallaEstadisticasSolicitudes[] referencia =
                new PantallaEstadisticasSolicitudes[1];

        SwingUtilities.invokeAndWait(() -> {
            referencia[0] = new PantallaEstadisticasSolicitudes(
                    servicio, MEDICO, true);
            ((JButton) buscar(referencia[0], "consultar")).doClick();
            assertEquals("Consultando estadísticas...",
                    mensaje(referencia[0]));
            assertFalse(((JButton) buscar(
                    referencia[0], "consultar")).isEnabled());
        });

        assertTrue(iniciada.await(2, TimeUnit.SECONDS));
        liberar.countDown();

        long limite = System.nanoTime()
                + TimeUnit.SECONDS.toNanos(3);
        AtomicBoolean habilitado = new AtomicBoolean();
        while (System.nanoTime() < limite && !habilitado.get()) {
            SwingUtilities.invokeAndWait(() ->
                    habilitado.set(((JButton) buscar(
                            referencia[0], "consultar")).isEnabled()));
            if (!habilitado.get()) {
                Thread.sleep(10);
            }
        }

        assertTrue(habilitado.get());
        assertTrue(mensaje(referencia[0])
                .contains("consultadas correctamente"));
    }
}
