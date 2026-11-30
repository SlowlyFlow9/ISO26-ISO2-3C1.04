package incidencia;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.Component;
import java.awt.Container;
import java.time.LocalDateTime;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import cita.Cita;
import cita.CitasServiceSimulado;
import cita.EstadoCita;
import paciente.Rol;
import paciente.Usuario;

/**
 * CU07: Pruebas del formulario Swing.
 */
class PantallaComunicarIncidenciaTest {

    private CitasServiceSimulado citas;
    private ServicioFalso servicio;
    private Usuario paciente;

    private static class ServicioFalso
            implements IncidenciasPacienteService {

        int llamadas;
        boolean fallar;
        DatosIncidenciaPaciente ultimosDatos;

        @Override
        public IncidenciaPaciente comunicarIncidencia(
                Usuario usuario,
                DatosIncidenciaPaciente datos) {

            llamadas++;
            ultimosDatos = datos;

            if (fallar) {
                throw new IllegalArgumentException(
                        "No se pudo registrar");
            }

            return new IncidenciaPaciente(
                    (long) llamadas,
                    10L,
                    datos.descripcion(),
                    LocalDateTime.of(2026, 11, 29, 16, 0),
                    datos.citaId());
        }
    }

    @BeforeEach
    void preparar() {

        paciente = new Usuario(
                "paciente1", Rol.PACIENTE);

        citas = new CitasServiceSimulado();
        citas.vincularPaciente("paciente1", 10L);

        servicio = new ServicioFalso();
    }

    private Cita crearCita(long pacienteId) {

        Cita cita = new Cita();
        cita.setPacienteId(pacienteId);
        cita.setMedicoId(20L);
        cita.setTipoPruebaId(30L);
        cita.setFechaHora(
                LocalDateTime.of(2026, 12, 5, 10, 0));
        cita.setEstado(EstadoCita.PROGRAMADA);

        return citas.agregarCita(cita);
    }

    private PantallaComunicarIncidencia crearPantalla()
            throws Exception {

        PantallaComunicarIncidencia[] pantalla =
                new PantallaComunicarIncidencia[1];

        SwingUtilities.invokeAndWait(() ->
                pantalla[0] = new PantallaComunicarIncidencia(
                        servicio, citas, paciente));

        return pantalla[0];
    }

    @Test
    void mostrarFormularioYCitas() throws Exception {

        crearCita(10L);

        var pantalla = crearPantalla();

        JTextArea descripcion = buscar(
                pantalla,
                "descripcionIncidencia",
                JTextArea.class);

        JComboBox<?> lista = buscar(
                pantalla,
                "listaCitasIncidencia",
                JComboBox.class);

        JButton boton = buscar(
                pantalla,
                "botonComunicarIncidencia",
                JButton.class);

        assertNotNull(descripcion);
        assertNotNull(lista);
        assertNotNull(boton);

        // Opcion sin cita y una cita propia.
        assertEquals(2, lista.getItemCount());
        assertTrue(boton.isEnabled());
    }

    @Test
    void descripcionObligatoria() throws Exception {

        var pantalla = crearPantalla();

        JButton boton = buscar(
                pantalla,
                "botonComunicarIncidencia",
                JButton.class);

        JLabel mensaje = buscar(
                pantalla,
                "mensajeIncidencia",
                JLabel.class);

        SwingUtilities.invokeAndWait(boton::doClick);

        assertEquals(0, servicio.llamadas);
        assertTrue(mensaje.getText().contains(
                "descripcion es obligatoria"));
    }

    @Test
    void comunicarIncidenciaSinCita() throws Exception {

        var pantalla = crearPantalla();

        JTextArea descripcion = buscar(
                pantalla,
                "descripcionIncidencia",
                JTextArea.class);

        JButton boton = buscar(
                pantalla,
                "botonComunicarIncidencia",
                JButton.class);

        JLabel mensaje = buscar(
                pantalla,
                "mensajeIncidencia",
                JLabel.class);

        SwingUtilities.invokeAndWait(() -> {
            descripcion.setText("Problema con la aplicacion");
            boton.doClick();
        });

        assertEquals(1, servicio.llamadas);
        assertEquals(
                "Problema con la aplicacion",
                servicio.ultimosDatos.descripcion());
        assertNull(servicio.ultimosDatos.citaId());

        assertTrue(mensaje.getText().contains(
                "Incidencia registrada con ID 1"));

        assertEquals("", descripcion.getText());
    }

    @Test
    void comunicarIncidenciaConCita() throws Exception {

        Cita cita = crearCita(10L);

        var pantalla = crearPantalla();

        JTextArea descripcion = buscar(
                pantalla,
                "descripcionIncidencia",
                JTextArea.class);

        JComboBox<?> lista = buscar(
                pantalla,
                "listaCitasIncidencia",
                JComboBox.class);

        JButton boton = buscar(
                pantalla,
                "botonComunicarIncidencia",
                JButton.class);

        SwingUtilities.invokeAndWait(() -> {
            descripcion.setText("Error con mi cita");
            lista.setSelectedIndex(1);
            boton.doClick();
        });

        assertEquals(1, servicio.llamadas);
        assertEquals(
                cita.getId(),
                servicio.ultimosDatos.citaId());
    }

    @Test
    void mostrarErrorDelServicio() throws Exception {

        servicio.fallar = true;

        var pantalla = crearPantalla();

        JTextArea descripcion = buscar(
                pantalla,
                "descripcionIncidencia",
                JTextArea.class);

        JButton boton = buscar(
                pantalla,
                "botonComunicarIncidencia",
                JButton.class);

        JLabel mensaje = buscar(
                pantalla,
                "mensajeIncidencia",
                JLabel.class);

        SwingUtilities.invokeAndWait(() -> {
            descripcion.setText("Mi incidencia");
            boton.doClick();
        });

        assertTrue(mensaje.getText().startsWith("Error:"));
        assertEquals("Mi incidencia", descripcion.getText());
        assertTrue(boton.isEnabled());
    }

    @Test
    void noPermitirAccesoAMedico() throws Exception {

        paciente = new Usuario("medico", Rol.MEDICO);

        var pantalla = crearPantalla();

        JButton boton = buscar(
                pantalla,
                "botonComunicarIncidencia",
                JButton.class);

        assertFalse(boton.isEnabled());
        assertEquals(0, servicio.llamadas);
    }

    @Test
    void noMostrarCitasAjenas() throws Exception {

        crearCita(10L);
        crearCita(20L);

        var pantalla = crearPantalla();

        JComboBox<?> lista = buscar(
                pantalla,
                "listaCitasIncidencia",
                JComboBox.class);

        assertEquals(2, lista.getItemCount());
    }

    @Test
    void comprobarPermisosYDependencias() {

        assertTrue(
                PantallaComunicarIncidencia.disponiblePara(
                        paciente));

        assertFalse(
                PantallaComunicarIncidencia.disponiblePara(
                        new Usuario("medico", Rol.MEDICO)));

        assertFalse(
                PantallaComunicarIncidencia.disponiblePara(
                        null));

        assertThrows(IllegalArgumentException.class,
                () -> new PantallaComunicarIncidencia(
                        null, citas, paciente));

        assertThrows(IllegalArgumentException.class,
                () -> new PantallaComunicarIncidencia(
                        servicio, null, paciente));
    }

    private static <T extends Component> T buscar(
            Container contenedor,
            String nombre,
            Class<T> tipo) {

        for (Component componente :
                contenedor.getComponents()) {

            if (nombre.equals(componente.getName())
                    && tipo.isInstance(componente)) {

                return tipo.cast(componente);
            }

            if (componente instanceof Container hijo) {

                T encontrado = buscar(
                        hijo, nombre, tipo);

                if (encontrado != null) {
                    return encontrado;
                }
            }
        }

        return null;
    }
}
