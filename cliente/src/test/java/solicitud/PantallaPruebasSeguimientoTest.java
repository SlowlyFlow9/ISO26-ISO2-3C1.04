package solicitud;

import static org.junit.jupiter.api.Assertions.*;

import java.awt.Component;
import java.awt.Container;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import paciente.Rol;
import paciente.Usuario;

/**
 * CU09: Pruebas de la pantalla de pruebas de seguimiento.
 */
class PantallaPruebasSeguimientoTest {

    private static final Usuario PACIENTE = new Usuario("paciente1", Rol.PACIENTE);

    private final List<SolicitudPrueba> seguimientos = new ArrayList<>();
    private boolean fallar;
    private int llamadas;

    private final SeguimientosService servicio = new SeguimientosService() {

        @Override
        public List<SolicitudPrueba> listarMisSeguimientos(Usuario usuario) {
            llamadas++;
            if (fallar) {
                throw new IllegalStateException("caido");
            }
            return seguimientos;
        }

        @Override
        public List<RevisionPeriodica> listarMisRevisiones(Usuario usuario) {
            throw new UnsupportedOperationException();
        }
    };

    @BeforeEach
    void preparar() {

        seguimientos.add(new SolicitudPrueba(5, 10, 20, 30, "Control", "Revision",
                Prioridad.ORDINARIA, LocalDateTime.of(2026, 11, 1, 9, 0),
                EstadoSolicitud.PENDIENTE_CITACION, 3, UnidadPeriodicidad.MESES, 4, null));
    }

    private PantallaPruebasSeguimiento crear(Usuario usuario) throws Exception {

        PantallaPruebasSeguimiento[] pantalla = new PantallaPruebasSeguimiento[1];

        SwingUtilities.invokeAndWait(() ->
                pantalla[0] = new PantallaPruebasSeguimiento(servicio, usuario));

        return pantalla[0];
    }

    @Test
    void muestraLosSeguimientos() throws Exception {

        var pantalla = crear(PACIENTE);
        JTable tabla = buscar(pantalla, "tablaSeguimientos", JTable.class);

        assertEquals(1, tabla.getRowCount());
        assertEquals(30L, tabla.getValueAt(0, 0));
        assertEquals("01/11/2026", tabla.getValueAt(0, 1));
        assertEquals("cada 3 meses", tabla.getValueAt(0, 2));
        assertEquals(4, tabla.getValueAt(0, 3));
        assertEquals("Pendiente de cita", tabla.getValueAt(0, 4));
        assertFalse(tabla.isCellEditable(0, 0));
        assertEquals("", texto(pantalla));
    }

    @Test
    void sinFechaMuestraCeldaVacia() throws Exception {

        seguimientos.clear();
        seguimientos.add(new SolicitudPrueba(6, 10, 20, 30, "Control", "Revision",
                Prioridad.ORDINARIA, null, EstadoSolicitud.CITADA,
                1, UnidadPeriodicidad.SEMANAS, 2, null));

        JTable tabla = buscar(crear(PACIENTE), "tablaSeguimientos", JTable.class);

        assertEquals("", tabla.getValueAt(0, 1));
        assertEquals("cada semana", tabla.getValueAt(0, 2));
    }

    @Test
    void periodicidadLegible() {

        assertEquals("cada día", PantallaPruebasSeguimiento.periodicidad(1, UnidadPeriodicidad.DIAS));
        assertEquals("cada 10 días", PantallaPruebasSeguimiento.periodicidad(10, UnidadPeriodicidad.DIAS));
        assertEquals("cada 2 semanas", PantallaPruebasSeguimiento.periodicidad(2, UnidadPeriodicidad.SEMANAS));
        assertEquals("cada mes", PantallaPruebasSeguimiento.periodicidad(1, UnidadPeriodicidad.MESES));
    }

    @Test
    void estadosLegibles() {

        assertEquals("Citada", PantallaPruebasSeguimiento.estado(EstadoSolicitud.CITADA));
        assertEquals("Realizada", PantallaPruebasSeguimiento.estado(EstadoSolicitud.REALIZADA));
        assertEquals("Anulada", PantallaPruebasSeguimiento.estado(EstadoSolicitud.ANULADA));
    }

    @Test
    void listaVacia() throws Exception {

        seguimientos.clear();

        assertEquals("No tienes pruebas de seguimiento", texto(crear(PACIENTE)));
    }

    @Test
    void errorAlCargar() throws Exception {

        fallar = true;

        var pantalla = crear(PACIENTE);

        assertEquals("Error: no se pudieron cargar las pruebas de seguimiento", texto(pantalla));
        assertEquals(0, buscar(pantalla, "tablaSeguimientos", JTable.class).getRowCount());
    }

    @Test
    void soloParaPacientes() throws Exception {

        var pantalla = crear(new Usuario("medico1", Rol.MEDICO));

        assertEquals("Esta pantalla es solo para pacientes", texto(pantalla));
        assertEquals(0, llamadas);
        assertFalse(PantallaPruebasSeguimiento.disponiblePara(null));
    }

    @Test
    void servicioObligatorio() {

        assertThrows(IllegalArgumentException.class,
                () -> new PantallaPruebasSeguimiento(null, PACIENTE));
    }

    private static String texto(Container pantalla) {
        return buscar(pantalla, "mensajeSeguimientos", JLabel.class).getText();
    }

    private static <T extends Component> T buscar(
            Container raiz, String nombre, Class<T> tipo) {

        for (Component hijo : raiz.getComponents()) {

            if (nombre.equals(hijo.getName()) && tipo.isInstance(hijo)) {
                return tipo.cast(hijo);
            }

            if (hijo instanceof Container contenedor) {
                try {
                    return buscar(contenedor, nombre, tipo);
                } catch (AssertionError e) {
                    //No esta en esta rama del arbol.
                }
            }
        }

        throw new AssertionError("No se encontro " + nombre);
    }
}
