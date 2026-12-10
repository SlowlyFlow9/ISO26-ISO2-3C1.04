package reporte;

import java.awt.Component;
import java.awt.Container;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;

import paciente.Rol;
import paciente.Usuario;
import paciente.SinPermisoException;
import paciente.ServicioNoDisponibleException;

import static org.junit.jupiter.api.Assertions.*;

class PantallaEstadisticasGlobalesTest {

    private static final Usuario ADMIN =
            new Usuario(
                    "Administrador", Rol.ADMINISTRADOR);

    private static final EstadisticasGlobales DATOS =
            new EstadisticasGlobales(
                    10, 8, 2,
                    20, 5, 6, 7, 2,
                    15, 4, 5, 2, 4);

    private static final EstadisticasGlobales VACIAS =
            new EstadisticasGlobales(
                    0, 0, 0,
                    0, 0, 0, 0, 0,
                    0, 0, 0, 0, 0);

    private PantallaEstadisticasGlobales crearPantalla(
            EstadisticasGlobalesService servicio,
            Usuario usuario) throws Exception {

        AtomicReference<PantallaEstadisticasGlobales>
                pantalla = new AtomicReference<>();

        SwingUtilities.invokeAndWait(() ->

                pantalla.set(
                        new PantallaEstadisticasGlobales(
                                servicio,
                                usuario,
                                false)));

        return pantalla.get();
    }

    private Component buscarComponente(
            Container contenedor, String nombre) {

        for (Component componente :
                contenedor.getComponents()) {

            if (nombre.equals(componente.getName())) {
                return componente;
            }

            if (componente instanceof Container hijo) {

                Component encontrado =
                        buscarComponente(hijo, nombre);

                if (encontrado != null) {
                    return encontrado;
                }
            }
        }

        return null;
    }

    private JButton boton(
            PantallaEstadisticasGlobales pantalla) {

        JButton boton = (JButton) buscarComponente(
                pantalla, "btnGenerar");

        assertNotNull(boton);

        return boton;
    }

    private String texto(
            PantallaEstadisticasGlobales pantalla,
            String nombre) throws Exception {

        AtomicReference<String> texto =
                new AtomicReference<>();

        SwingUtilities.invokeAndWait(() -> {

            JLabel etiqueta = (JLabel) buscarComponente(
                    pantalla, nombre);

            assertNotNull(etiqueta);

            texto.set(etiqueta.getText());
        });

        return texto.get();
    }

    private boolean botonHabilitado(
            PantallaEstadisticasGlobales pantalla)
            throws Exception {

        AtomicReference<Boolean> habilitado =
                new AtomicReference<>();

        SwingUtilities.invokeAndWait(() ->
                habilitado.set(
                        boton(pantalla).isEnabled()));

        return habilitado.get();
    }

    private void pulsarYEsperar(
            PantallaEstadisticasGlobales pantalla)
            throws Exception {

        CountDownLatch terminado = new CountDownLatch(1);

        SwingUtilities.invokeAndWait(() -> {

            JButton boton = boton(pantalla);

            boton.addPropertyChangeListener(
                    "enabled", evento -> {

                        if (Boolean.TRUE.equals(
                                evento.getNewValue())) {

                            terminado.countDown();
                        }
                    });

            boton.doClick(0);
        });

        assertTrue(
                terminado.await(5, TimeUnit.SECONDS),
                "La consulta no ha finalizado");

        SwingUtilities.invokeAndWait(() -> {});
    }

    @Test
    void administradorPuedeConsultar() throws Exception {

        PantallaEstadisticasGlobales pantalla =
                crearPantalla(usuario -> DATOS, ADMIN);

        assertTrue(botonHabilitado(pantalla));
    }

    @Test
    void indicadoresInicialmenteVacios()
            throws Exception {

        PantallaEstadisticasGlobales pantalla =
                crearPantalla(usuario -> DATOS, ADMIN);

        assertEquals("-", texto(pantalla, "totalPacientes"));
        assertEquals("-", texto(pantalla, "totalSolicitudes"));
        assertEquals("-", texto(pantalla, "totalCitas"));
    }

    @Test
    void generaYVisualizaTodosLosIndicadores()
            throws Exception {

        PantallaEstadisticasGlobales pantalla =
                crearPantalla(usuario -> DATOS, ADMIN);

        pulsarYEsperar(pantalla);

        assertEquals("10", texto(
                pantalla, "totalPacientes"));

        assertEquals("8", texto(
                pantalla, "pacientesActivos"));

        assertEquals("2", texto(
                pantalla, "pacientesInactivos"));

        assertEquals("20", texto(
                pantalla, "totalSolicitudes"));

        assertEquals("5", texto(
                pantalla, "solicitudesPendientes"));

        assertEquals("6", texto(
                pantalla, "solicitudesCitadas"));

        assertEquals("7", texto(
                pantalla, "solicitudesRealizadas"));

        assertEquals("2", texto(
                pantalla, "solicitudesAnuladas"));

        assertEquals("15", texto(
                pantalla, "totalCitas"));

        assertEquals("4", texto(
                pantalla, "citasProgramadas"));

        assertEquals("5", texto(
                pantalla, "citasConfirmadas"));

        assertEquals("2", texto(
                pantalla, "citasCanceladas"));

        assertEquals("4", texto(
                pantalla, "citasRealizadas"));
    }

    @Test
    void muestraMensajeDeExito() throws Exception {

        PantallaEstadisticasGlobales pantalla =
                crearPantalla(usuario -> DATOS, ADMIN);

        pulsarYEsperar(pantalla);

        assertEquals(
                "Estadísticas actualizadas correctamente",
                texto(pantalla, "lblEstado"));

        assertTrue(botonHabilitado(pantalla));
    }

    @Test
    void muestraAusenciaDeDatos() throws Exception {

        PantallaEstadisticasGlobales pantalla =
                crearPantalla(usuario -> VACIAS, ADMIN);

        pulsarYEsperar(pantalla);

        assertEquals("0", texto(
                pantalla, "totalPacientes"));

        assertEquals("0", texto(
                pantalla, "totalSolicitudes"));

        assertEquals("0", texto(
                pantalla, "totalCitas"));

        assertEquals(
                "No hay datos registrados en el sistema",
                texto(pantalla, "lblEstado"));
    }

    @Test
    void actualizaEstadisticas() throws Exception {

        AtomicInteger llamadas = new AtomicInteger();

        PantallaEstadisticasGlobales pantalla =
                crearPantalla(usuario -> {

                    if (llamadas.incrementAndGet() == 1) {
                        return VACIAS;
                    }

                    return DATOS;

                }, ADMIN);

        pulsarYEsperar(pantalla);

        assertEquals("0", texto(
                pantalla, "totalPacientes"));

        pulsarYEsperar(pantalla);

        assertEquals("10", texto(
                pantalla, "totalPacientes"));

        assertEquals(2, llamadas.get());
    }

    @Test
    void medicoNoPuedeConsultar() throws Exception {

        AtomicInteger llamadas = new AtomicInteger();

        Usuario medico = new Usuario(
                "Medico", Rol.MEDICO);

        PantallaEstadisticasGlobales pantalla =
                crearPantalla(usuario -> {

                    llamadas.incrementAndGet();

                    return DATOS;

                }, medico);

        assertFalse(botonHabilitado(pantalla));

        SwingUtilities.invokeAndWait(() ->
                boton(pantalla).doClick(0));

        assertEquals(0, llamadas.get());

        assertTrue(texto(pantalla, "lblEstado")
                .contains("administrador"));
    }

    @Test
    void administrativoNoPuedeConsultar()
            throws Exception {

        PantallaEstadisticasGlobales pantalla =
                crearPantalla(usuario -> DATOS,
                        new Usuario(
                                "Administrativo",
                                Rol.PERSONAL_ADMINISTRATIVO));

        assertFalse(botonHabilitado(pantalla));
    }

    @Test
    void pacienteNoPuedeConsultar() throws Exception {

        PantallaEstadisticasGlobales pantalla =
                crearPantalla(usuario -> DATOS,
                        new Usuario("Paciente", Rol.PACIENTE));

        assertFalse(botonHabilitado(pantalla));
    }

    @Test
    void usuarioNuloNoPuedeConsultar() throws Exception {

        PantallaEstadisticasGlobales pantalla =
                crearPantalla(usuario -> DATOS, null);

        assertFalse(botonHabilitado(pantalla));
    }

    @Test
    void muestraErrorDeComunicacion()
            throws Exception {

        PantallaEstadisticasGlobales pantalla =
                crearPantalla(usuario -> {

                    throw new ServicioNoDisponibleException(
                            "Servidor no disponible");

                }, ADMIN);

        pulsarYEsperar(pantalla);

        assertEquals(
                "Error: Servidor no disponible",
                texto(pantalla, "lblEstado"));

        assertTrue(botonHabilitado(pantalla));
    }

    @Test
    void muestraErrorDePermisosDelServidor()
            throws Exception {

        PantallaEstadisticasGlobales pantalla =
                crearPantalla(usuario -> {

                    throw new SinPermisoException(
                            "Acceso denegado");

                }, ADMIN);

        pulsarYEsperar(pantalla);

        assertEquals("Error: Acceso denegado",
                texto(pantalla, "lblEstado"));
    }

    @Test
    void muestraErrorSiRespuestaEsNula()
            throws Exception {

        PantallaEstadisticasGlobales pantalla =
                crearPantalla(usuario -> null, ADMIN);

        pulsarYEsperar(pantalla);

        assertEquals(
                "Error: No se recibieron estadísticas del servidor",
                texto(pantalla, "lblEstado"));
    }

    @Test
    void muestraMensajeGenericoSiErrorNoTieneMensaje()
            throws Exception {

        PantallaEstadisticasGlobales pantalla =
                crearPantalla(usuario -> {

                    throw new IllegalStateException();

                }, ADMIN);

        pulsarYEsperar(pantalla);

        assertEquals(
                "Error: No se pudieron consultar las estadísticas",
                texto(pantalla, "lblEstado"));
    }

    @Test
    void consultaNoBloqueaInterfaz()
            throws Exception {

        CountDownLatch iniciada = new CountDownLatch(1);

        CountDownLatch continuar = new CountDownLatch(1);

        CountDownLatch finalizada = new CountDownLatch(1);

        PantallaEstadisticasGlobales pantalla =
                crearPantalla(usuario -> {

                    iniciada.countDown();

                    try {

                        continuar.await(
                                10, TimeUnit.SECONDS);

                    } catch (InterruptedException e) {

                        Thread.currentThread().interrupt();

                        throw new ServicioNoDisponibleException(
                                "Consulta interrumpida", e);
                    }

                    return DATOS;

                }, ADMIN);

        try {

            SwingUtilities.invokeAndWait(() -> {

                JButton boton = boton(pantalla);

                boton.addPropertyChangeListener(
                        "enabled", evento -> {

                            if (Boolean.TRUE.equals(
                                    evento.getNewValue())) {

                                finalizada.countDown();
                            }
                        });

                boton.doClick(0);
            });

            assertTrue(iniciada.await(
                    5, TimeUnit.SECONDS));

            assertFalse(botonHabilitado(pantalla));

            assertEquals(
                    "Consultando estadísticas...",
                    texto(pantalla, "lblEstado"));

        } finally {

            continuar.countDown();
        }

        assertTrue(finalizada.await(
                5, TimeUnit.SECONDS));

        assertTrue(botonHabilitado(pantalla));
    }

    @Test
    void utilizaUsuarioAdministradorEnServicio()
            throws Exception {

        AtomicReference<Usuario> recibido =
                new AtomicReference<>();

        PantallaEstadisticasGlobales pantalla =
                crearPantalla(usuario -> {

                    recibido.set(usuario);

                    return DATOS;

                }, ADMIN);

        pulsarYEsperar(pantalla);

        assertEquals(ADMIN, recibido.get());
    }

    @Test
    void errorDuranteActualizacionMantieneDatosAnteriores()
            throws Exception {

        AtomicInteger llamadas = new AtomicInteger();

        PantallaEstadisticasGlobales pantalla =
                crearPantalla(usuario -> {

                    if (llamadas.incrementAndGet() == 1) {

                        return DATOS;
                    }

                    throw new ServicioNoDisponibleException(
                            "Error de conexión");

                }, ADMIN);

        pulsarYEsperar(pantalla);

        pulsarYEsperar(pantalla);

        assertEquals("10", texto(
                pantalla, "totalPacientes"));

        assertEquals("Error: Error de conexión",
                texto(pantalla, "lblEstado"));

        assertTrue(botonHabilitado(pantalla));
    }
}