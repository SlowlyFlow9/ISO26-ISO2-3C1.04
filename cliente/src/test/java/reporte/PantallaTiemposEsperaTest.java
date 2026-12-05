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
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;

import paciente.Rol;
import paciente.ServicioNoDisponibleException;
import paciente.Usuario;
import solicitud.Prioridad;

class PantallaTiemposEsperaTest {

    private static final Usuario ADMIN =
            new Usuario("admin", Rol.PERSONAL_ADMINISTRATIVO);
    private static final LocalDate DESDE =
            LocalDate.of(2026, 12, 1);
    private static final LocalDate HASTA =
            LocalDate.of(2026, 12, 3);

    private static InformeTiemposEspera informeConDatos() {
        return new InformeTiemposEspera(
                DESDE.toString(),
                HASTA.toString(),
                List.of(
                        new InformeTiemposEspera.GrupoTiemposEspera(
                                7, Prioridad.URGENTE,
                                2, 1.25, 1, 0.5),
                        new InformeTiemposEspera.GrupoTiemposEspera(
                                8, Prioridad.ORDINARIA,
                                0, null, 2, 1.0)));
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
            PantallaTiemposEspera pantalla, String nombre) {
        return (JTextField) buscar(pantalla, nombre);
    }

    private static JComboBox<?> prioridad(
            PantallaTiemposEspera pantalla) {
        return (JComboBox<?>) buscar(pantalla, "prioridad");
    }

    private static JButton consultar(PantallaTiemposEspera pantalla) {
        return (JButton) buscar(pantalla, "consultar");
    }

    private static JTable tabla(PantallaTiemposEspera pantalla) {
        return (JTable) buscar(pantalla, "tablaTiemposEspera");
    }

    private static String mensaje(PantallaTiemposEspera pantalla) {
        return ((JLabel) buscar(pantalla, "mensaje")).getText();
    }

    private static TiemposEsperaService servicio(
            InformeTiemposEspera informe) {
        return (usuario, desde, hasta, tipoPruebaId, prioridad) -> informe;
    }

    @Test
    void disponibleSoloParaPersonalAdministrativo() {
        assertTrue(PantallaTiemposEspera.disponiblePara(ADMIN));
        assertFalse(PantallaTiemposEspera.disponiblePara(
                new Usuario("medico", Rol.MEDICO)));
        assertFalse(PantallaTiemposEspera.disponiblePara(null));
    }

    @Test
    void exigeServicio() {
        assertThrows(IllegalArgumentException.class,
                () -> new PantallaTiemposEspera(null, ADMIN));
    }

    @Test
    void construyeFormularioConComponentesIdentificables()
            throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var pantalla = new PantallaTiemposEspera(
                    servicio(informeConDatos()), ADMIN);
            assertNotNull(campo(pantalla, "desde"));
            assertNotNull(campo(pantalla, "hasta"));
            assertNotNull(campo(pantalla, "tipoPruebaId"));
            assertNotNull(prioridad(pantalla));
            assertNotNull(consultar(pantalla));
            assertNotNull(tabla(pantalla));
            assertEquals(0, tabla(pantalla).getRowCount());
            assertFalse(tabla(pantalla).getModel()
                    .isCellEditable(0, 0));
        });
    }

    @Test
    void consultaYPresentaPromediosYPendientes()
            throws Exception {
        AtomicReference<Long> tipoRecibido = new AtomicReference<>();
        AtomicReference<Prioridad> prioridadRecibida =
                new AtomicReference<>();
        TiemposEsperaService service =
                (usuario, desde, hasta, tipoPruebaId, prioridad) -> {
                    tipoRecibido.set(tipoPruebaId);
                    prioridadRecibida.set(prioridad);
                    return informeConDatos();
                };

        SwingUtilities.invokeAndWait(() -> {
            var pantalla = new PantallaTiemposEspera(service, ADMIN);
            completarPeriodo(pantalla);
            campo(pantalla, "tipoPruebaId").setText("7");
            prioridad(pantalla).setSelectedItem("URGENTE");
            consultar(pantalla).doClick();

            assertEquals(2, tabla(pantalla).getRowCount());
            assertEquals(7L, tabla(pantalla).getValueAt(0, 0));
            assertEquals(Prioridad.URGENTE,
                    tabla(pantalla).getValueAt(0, 1));
            assertEquals("1,25 días", tabla(pantalla).getValueAt(0, 3));
            assertEquals("0,50 días", tabla(pantalla).getValueAt(0, 5));
            assertEquals("Sin datos", tabla(pantalla).getValueAt(1, 3));
            assertTrue(mensaje(pantalla)
                    .contains("Informe generado correctamente"));
        });

        assertEquals(7L, tipoRecibido.get());
        assertEquals(Prioridad.URGENTE, prioridadRecibida.get());
    }

    @Test
    void validaFechasYTipoAntesDeConsultar()
            throws Exception {
        AtomicBoolean llamada = new AtomicBoolean();
        TiemposEsperaService service =
                (usuario, desde, hasta, tipoPruebaId, prioridad) -> {
                    llamada.set(true);
                    return informeConDatos();
                };
        SwingUtilities.invokeAndWait(() -> {
            var pantalla = new PantallaTiemposEspera(service, ADMIN);
            campo(pantalla, "desde").setText("fecha");
            campo(pantalla, "hasta").setText("2026-12-03");
            consultar(pantalla).doClick();
            assertTrue(mensaje(pantalla).contains("formato AAAA-MM-DD"));

            completarPeriodo(pantalla);
            campo(pantalla, "tipoPruebaId").setText("abc");
            consultar(pantalla).doClick();
            assertTrue(mensaje(pantalla).contains("identificador"));
        });
        assertFalse(llamada.get());
    }

    @Test
    void muestraErrorYPermiteReintentar()
            throws Exception {
        AtomicBoolean primera = new AtomicBoolean(true);
        TiemposEsperaService service =
                (usuario, desde, hasta, tipoPruebaId, prioridad) -> {
                    if (primera.getAndSet(false)) {
                        throw new ServicioNoDisponibleException(
                                "Sin conexión");
                    }
                    return informeConDatos();
                };
        SwingUtilities.invokeAndWait(() -> {
            var pantalla = new PantallaTiemposEspera(service, ADMIN);
            completarPeriodo(pantalla);
            consultar(pantalla).doClick();
            assertTrue(mensaje(pantalla).contains("Sin conexión"));
            consultar(pantalla).doClick();
            assertEquals(2, tabla(pantalla).getRowCount());
        });
    }

    @Test
    void informaCuandoNoHayGrupos()
            throws Exception {
        var vacio = new InformeTiemposEspera(
                DESDE.toString(), HASTA.toString(), List.of());
        SwingUtilities.invokeAndWait(() -> {
            var pantalla = new PantallaTiemposEspera(
                    servicio(vacio), ADMIN);
            completarPeriodo(pantalla);
            consultar(pantalla).doClick();
            assertEquals(0, tabla(pantalla).getRowCount());
            assertTrue(mensaje(pantalla)
                    .contains("No hay solicitudes en el periodo"));
        });
    }

    @Test
    void muestraCargaYDeshabilitaElFormularioAsincrono()
            throws Exception {
        CountDownLatch iniciada = new CountDownLatch(1);
        CountDownLatch liberar = new CountDownLatch(1);
        TiemposEsperaService service =
                (usuario, desde, hasta, tipoPruebaId, prioridad) -> {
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
        PantallaTiemposEspera[] referencia =
                new PantallaTiemposEspera[1];

        SwingUtilities.invokeAndWait(() -> {
            referencia[0] = new PantallaTiemposEspera(
                    service, ADMIN, true);
            completarPeriodo(referencia[0]);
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
    void muestraErroresDeConsultaAsincrona()
            throws Exception {
        CountDownLatch iniciada = new CountDownLatch(1);
        TiemposEsperaService service =
                (usuario, desde, hasta, tipoPruebaId, prioridad) -> {
                    iniciada.countDown();
                    throw new ServicioNoDisponibleException(
                            "Sin conexión");
                };
        PantallaTiemposEspera[] referencia =
                new PantallaTiemposEspera[1];

        SwingUtilities.invokeAndWait(() -> {
            referencia[0] = new PantallaTiemposEspera(
                    service, ADMIN, true);
            completarPeriodo(referencia[0]);
            consultar(referencia[0]).doClick();
        });

        assertTrue(iniciada.await(2, TimeUnit.SECONDS));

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
        assertTrue(mensaje(referencia[0]).contains("Sin conexión"));
    }

    @Test
    void usuarioSinPermisoNoPuedeConsultar()
            throws Exception {
        AtomicBoolean llamada = new AtomicBoolean();
        TiemposEsperaService service =
                (usuario, desde, hasta, tipoPruebaId, prioridad) -> {
                    llamada.set(true);
                    return informeConDatos();
                };
        SwingUtilities.invokeAndWait(() -> {
            var pantalla = new PantallaTiemposEspera(
                    service, new Usuario("medico", Rol.MEDICO));
            assertNull(buscar(pantalla, "consultar"));
            assertTrue(mensaje(pantalla)
                    .contains("Solo Personal Administrativo"));
        });
        assertFalse(llamada.get());
    }

    private static void completarPeriodo(PantallaTiemposEspera pantalla) {
        campo(pantalla, "desde").setText("2026-12-01");
        campo(pantalla, "hasta").setText("2026-12-03");
    }
}
