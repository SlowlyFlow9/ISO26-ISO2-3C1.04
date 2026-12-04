package encuesta;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.Component;
import java.awt.Container;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import cita.Cita;
import cita.EstadoCita;
import paciente.Rol;
import paciente.Usuario;

/**
 * CU08: Pruebas de la pantalla de encuesta de satisfacción.
 */
class PantallaEncuestaSatisfaccionTest {

    private static final Usuario PACIENTE =
            new Usuario("paciente1", Rol.PACIENTE);

    private ServicioFalso servicio;

    private static class ServicioFalso implements EncuestasService {

        List<Cita> pendientes = new ArrayList<>();
        boolean fallarListado;
        Exception errorRespuesta;
        DatosEncuesta ultimosDatos;
        int respuestas;

        @Override
        public List<Cita> listarPendientes(Usuario usuario) {

            if (fallarListado) {
                throw new IllegalStateException("caido");
            }

            return pendientes;
        }

        @Override
        public EncuestaSatisfaccion responder(
                Usuario usuario, DatosEncuesta datos) throws CitaNoValorableException {

            respuestas++;
            ultimosDatos = datos;

            if (errorRespuesta instanceof CitaNoValorableException e) {
                throw e;
            }

            return new EncuestaSatisfaccion(
                    (long) respuestas, 10L, datos.citaId(),
                    datos.puntuacion(), datos.comentario(),
                    LocalDateTime.of(2026, 12, 4, 12, 0));
        }
    }

    @BeforeEach
    void preparar() {

        servicio = new ServicioFalso();
        servicio.pendientes.add(cita(7L));
        servicio.pendientes.add(cita(8L));
    }

    private static Cita cita(long id) {

        Cita cita = new Cita();
        cita.setId(id);
        cita.setPacienteId(10L);
        cita.setTipoPruebaId(30L);
        cita.setFechaHora(LocalDateTime.of(2026, 11, 20, 10, 0));
        cita.setEstado(EstadoCita.REALIZADA);

        return cita;
    }

    private PantallaEncuestaSatisfaccion crear(Usuario usuario) throws Exception {

        PantallaEncuestaSatisfaccion[] pantalla =
                new PantallaEncuestaSatisfaccion[1];

        SwingUtilities.invokeAndWait(() ->
                pantalla[0] = new PantallaEncuestaSatisfaccion(
                        servicio, usuario));

        return pantalla[0];
    }

    @Test
    void muestraPruebasPendientesYBotonDesactivado() throws Exception {

        var pantalla = crear(PACIENTE);

        JTable tabla = buscar(pantalla, "tablaPruebasPendientes", JTable.class);

        assertEquals(2, tabla.getRowCount());
        assertEquals(7L, tabla.getValueAt(0, 0));
        assertEquals("20/11/2026 10:00", tabla.getValueAt(0, 2));
        assertFalse(tabla.isCellEditable(0, 0));
        assertFalse(buscar(pantalla, "botonEnviarEncuesta", JButton.class).isEnabled());
    }

    @Test
    void enviarEncuestaQuitaLaPruebaDeLaLista() throws Exception {

        var pantalla = crear(PACIENTE);

        JTable tabla = buscar(pantalla, "tablaPruebasPendientes", JTable.class);
        JButton boton = buscar(pantalla, "botonEnviarEncuesta", JButton.class);

        SwingUtilities.invokeAndWait(() -> {
            tabla.setRowSelectionInterval(1, 1);
            buscar(pantalla, "puntuacionEncuesta", JComboBox.class)
                    .setSelectedItem(3);
            buscar(pantalla, "comentarioEncuesta", JTextArea.class)
                    .setText("Muy amables");
            assertTrue(boton.isEnabled());
            boton.doClick();
        });

        assertEquals(new DatosEncuesta(8L, 3, "Muy amables"), servicio.ultimosDatos);
        assertEquals(1, tabla.getRowCount());
        assertEquals(7L, tabla.getValueAt(0, 0));
        assertEquals("Gracias. Encuesta registrada con ID 1", texto(pantalla));
        assertEquals("", buscar(pantalla, "comentarioEncuesta", JTextArea.class).getText());
    }

    @Test
    void comentarioDemasiadoLargoNoSeEnvia() throws Exception {

        var pantalla = crear(PACIENTE);

        SwingUtilities.invokeAndWait(() -> {
            buscar(pantalla, "tablaPruebasPendientes", JTable.class)
                    .setRowSelectionInterval(0, 0);
            buscar(pantalla, "comentarioEncuesta", JTextArea.class)
                    .setText("x".repeat(501));
            pantalla.enviar();
        });

        assertEquals(0, servicio.respuestas);
        assertTrue(texto(pantalla).startsWith("Error: El comentario"));
    }

    @Test
    void errorDelServidorSeMuestraYLaPruebaSigue() throws Exception {

        servicio.errorRespuesta = new CitaNoValorableException(
                "La prueba ya tiene una encuesta");

        var pantalla = crear(PACIENTE);
        JTable tabla = buscar(pantalla, "tablaPruebasPendientes", JTable.class);

        SwingUtilities.invokeAndWait(() -> {
            tabla.setRowSelectionInterval(0, 0);
            pantalla.enviar();
        });

        assertEquals("Error: La prueba ya tiene una encuesta", texto(pantalla));
        assertEquals(2, tabla.getRowCount());
        assertTrue(buscar(pantalla, "botonEnviarEncuesta", JButton.class).isEnabled());
    }

    @Test
    void sinSeleccionNoEnvia() throws Exception {

        var pantalla = crear(PACIENTE);

        SwingUtilities.invokeAndWait(pantalla::enviar);

        assertEquals(0, servicio.respuestas);
    }

    @Test
    void listaVacia() throws Exception {

        servicio.pendientes.clear();

        assertEquals("No tienes pruebas pendientes de valorar",
                texto(crear(PACIENTE)));
    }

    @Test
    void errorAlCargar() throws Exception {

        servicio.fallarListado = true;

        assertEquals("Error: no se pudieron cargar las pruebas",
                texto(crear(PACIENTE)));
    }

    @Test
    void soloParaPacientes() throws Exception {

        var pantalla = crear(new Usuario("medico1", Rol.MEDICO));

        assertEquals("Esta pantalla es solo para pacientes", texto(pantalla));
        assertEquals(0, buscar(pantalla, "tablaPruebasPendientes", JTable.class).getRowCount());
        assertFalse(PantallaEncuestaSatisfaccion.disponiblePara(null));
    }

    @Test
    void servicioObligatorio() {

        assertThrows(IllegalArgumentException.class,
                () -> new PantallaEncuestaSatisfaccion(null, PACIENTE));
    }

    private static String texto(Container pantalla) {
        return buscar(pantalla, "mensajeEncuesta", JLabel.class).getText();
    }

    private static <T extends Component> T buscar(
            Container raiz, String nombre, Class<T> tipo) {

        for (Component hijo : raiz.getComponents()) {

            if (nombre.equals(hijo.getName()) && tipo.isInstance(hijo)) {
                return tipo.cast(hijo);
            }

            if (hijo instanceof Container contenedor) {
                T encontrado = buscarONull(contenedor, nombre, tipo);
                if (encontrado != null) {
                    return encontrado;
                }
            }
        }

        throw new AssertionError("No se encontro " + nombre);
    }

    private static <T extends Component> T buscarONull(
            Container raiz, String nombre, Class<T> tipo) {

        try {
            return buscar(raiz, nombre, tipo);
        } catch (AssertionError e) {
            return null;
        }
    }
}
