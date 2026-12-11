package reporte;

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
import paciente.Usuario;

class PantallaOcupacionAgendasTest {

    private static final Usuario ADMIN =
            new Usuario("admin",
                    Rol.PERSONAL_ADMINISTRATIVO);
    private static final LocalDate DESDE =
            LocalDate.of(2026, 12, 1);
    private static final LocalDate HASTA =
            LocalDate.of(2026, 12, 3);

    private static InformeOcupacionAgendas informeConDatos() {
        return new InformeOcupacionAgendas(
                DESDE.toString(),
                HASTA.toString(),
                List.of(
                        new InformeOcupacionAgendas.OcupacionAgenda(
                                4, 12, "2026-12-02", 1, 2, 50.0),
                        new InformeOcupacionAgendas.OcupacionAgenda(
                                5, 12, "2026-12-03", 0, 0, null)));
    }

    private static Component buscar(
            Container contenedor, String nombre) {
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

    private static JTextField campo(
            PantallaOcupacionAgendas pantalla, String nombre) {
        return (JTextField) buscar(pantalla, nombre);
    }

    private static JButton consultar(
            PantallaOcupacionAgendas pantalla) {
        return (JButton) buscar(pantalla, "consultar");
    }

    private static JTable tabla(PantallaOcupacionAgendas pantalla) {
        return (JTable) buscar(pantalla, "tablaAgendas");
    }

    private static String mensaje(PantallaOcupacionAgendas pantalla) {
        return ((JLabel) buscar(pantalla, "mensaje")).getText();
    }

    private static OcupacionAgendasService servicio(
            InformeOcupacionAgendas informe) {
        return (usuario, desde, hasta, medicoId, agendaId) -> informe;
    }

    @Test
    void disponibleSoloParaPersonalAdministrativo() {
        assertTrue(PantallaOcupacionAgendas.disponiblePara(ADMIN));
        assertFalse(PantallaOcupacionAgendas.disponiblePara(
                new Usuario("medico", Rol.MEDICO)));
        assertFalse(PantallaOcupacionAgendas.disponiblePara(null));
    }

    @Test
    void exigeServicio() {
        assertThrows(IllegalArgumentException.class,
                () -> new PantallaOcupacionAgendas(null, ADMIN));
    }

    @Test
    void construyeFormularioConComponentesIdentificables()
            throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var pantalla = new PantallaOcupacionAgendas(
                    servicio(informeConDatos()), ADMIN);
            assertNotNull(campo(pantalla, "desde"));
            assertNotNull(campo(pantalla, "hasta"));
            assertNotNull(campo(pantalla, "medicoId"));
            assertNotNull(campo(pantalla, "agendaId"));
            assertNotNull(consultar(pantalla));
            assertNotNull(tabla(pantalla));
            assertEquals(0, tabla(pantalla).getRowCount());
            assertFalse(tabla(pantalla).getModel()
                    .isCellEditable(0, 0));
        });
    }

    @Test
    void consultaYPresentaOcupacion()
            throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var pantalla = new PantallaOcupacionAgendas(
                    servicio(informeConDatos()), ADMIN);
            campo(pantalla, "desde").setText("2026-12-01");
            campo(pantalla, "hasta").setText("2026-12-03");
            campo(pantalla, "medicoId").setText("12");
            consultar(pantalla).doClick();

            assertEquals(2, tabla(pantalla).getRowCount());
            assertEquals(4L, tabla(pantalla).getValueAt(0, 0));
            assertEquals("50,00 %", tabla(pantalla).getValueAt(0, 5));
            assertEquals("Sin capacidad",
                    tabla(pantalla).getValueAt(1, 5));
            assertTrue(mensaje(pantalla)
                    .contains("Informe generado correctamente"));
        });
    }

    @Test
    void validaFechasYFiltrosAntesDeConsultar()
            throws Exception {
        AtomicBoolean llamada = new AtomicBoolean();
        OcupacionAgendasService service =
                (usuario, desde, hasta, medicoId, agendaId) -> {
                    llamada.set(true);
                    return informeConDatos();
                };
        SwingUtilities.invokeAndWait(() -> {
            var pantalla = new PantallaOcupacionAgendas(service, ADMIN);
            campo(pantalla, "desde").setText("fecha");
            campo(pantalla, "hasta").setText("2026-12-03");
            consultar(pantalla).doClick();
            assertTrue(mensaje(pantalla).contains("formato AAAA-MM-DD"));

            campo(pantalla, "desde").setText("2026-12-01");
            campo(pantalla, "medicoId").setText("abc");
            consultar(pantalla).doClick();
            assertTrue(mensaje(pantalla).contains("identificador"));
        });
        assertFalse(llamada.get());
    }

    @Test
    void muestraErrorYPermiteNuevaConsulta()
            throws Exception {
        AtomicBoolean primera = new AtomicBoolean(true);
        OcupacionAgendasService service =
                (usuario, desde, hasta, medicoId, agendaId) -> {
                    if (primera.getAndSet(false)) {
                        throw new ServicioNoDisponibleException("Sin conexión");
                    }
                    return informeConDatos();
                };
        SwingUtilities.invokeAndWait(() -> {
            var pantalla = new PantallaOcupacionAgendas(service, ADMIN);
            campo(pantalla, "desde").setText("2026-12-01");
            campo(pantalla, "hasta").setText("2026-12-03");
            consultar(pantalla).doClick();
            assertTrue(mensaje(pantalla).contains("Sin conexión"));
            consultar(pantalla).doClick();
            assertEquals(2, tabla(pantalla).getRowCount());
        });
    }

    @Test
    void informaCuandoNoHayAgendas()
            throws Exception {
        var vacio = new InformeOcupacionAgendas(
                DESDE.toString(), HASTA.toString(), List.of());
        SwingUtilities.invokeAndWait(() -> {
            var pantalla = new PantallaOcupacionAgendas(
                    servicio(vacio), ADMIN);
            campo(pantalla, "desde").setText("2026-12-01");
            campo(pantalla, "hasta").setText("2026-12-03");
            consultar(pantalla).doClick();
            assertEquals(0, tabla(pantalla).getRowCount());
            assertTrue(mensaje(pantalla)
                    .contains("No hay agendas en el periodo"));
        });
    }

    @Test
    void muestraCargaYDeshabilitaElFormularioAsincrono()
            throws Exception {
        CountDownLatch iniciada = new CountDownLatch(1);
        CountDownLatch liberar = new CountDownLatch(1);
        OcupacionAgendasService service =
                (usuario, desde, hasta, medicoId, agendaId) -> {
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
                    return informeConDatos();
                };
        PantallaOcupacionAgendas[] referencia =
                new PantallaOcupacionAgendas[1];

        SwingUtilities.invokeAndWait(() -> {
            referencia[0] = new PantallaOcupacionAgendas(
                    service, ADMIN, true);
            campo(referencia[0], "desde").setText("2026-12-01");
            campo(referencia[0], "hasta").setText("2026-12-03");
            consultar(referencia[0]).doClick();
            assertTrue(mensaje(referencia[0])
                    .contains("Consultando informe"));
            assertFalse(consultar(referencia[0]).isEnabled());
        });

        assertTrue(iniciada.await(2, TimeUnit.SECONDS));
        liberar.countDown();

        long limite = System.nanoTime()
                + TimeUnit.SECONDS.toNanos(3);
        AtomicBoolean habilitado = new AtomicBoolean();
        while (System.nanoTime() < limite && !habilitado.get()) {
            SwingUtilities.invokeAndWait(() ->
                    habilitado.set(consultar(referencia[0]).isEnabled()));
            if (!habilitado.get()) {
                Thread.sleep(10);
            }
        }
        assertTrue(habilitado.get());
        assertTrue(mensaje(referencia[0])
                .contains("Informe generado correctamente"));
    }

    @Test
    void pantallaDeUsuarioSinPermisoNoPermiteConsultar()
            throws Exception {
        AtomicBoolean llamada = new AtomicBoolean();
        OcupacionAgendasService service =
                (usuario, desde, hasta, medicoId, agendaId) -> {
                    llamada.set(true);
                    return informeConDatos();
                };
        SwingUtilities.invokeAndWait(() -> {
            var pantalla = new PantallaOcupacionAgendas(
                    service, new Usuario("medico", Rol.MEDICO));
            assertNull(buscar(pantalla, "consultar"));
            assertTrue(mensaje(pantalla)
                    .contains("Solo Personal Administrativo"));
        });
        assertFalse(llamada.get());
    }
}
