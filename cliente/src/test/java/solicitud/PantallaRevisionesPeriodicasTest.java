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
 * CU10: Pruebas de la pantalla de revisiones periódicas.
 */
class PantallaRevisionesPeriodicasTest {

    private static final Usuario PACIENTE = new Usuario("paciente1", Rol.PACIENTE);

    private final List<RevisionPeriodica> revisiones = new ArrayList<>();
    private boolean fallar;
    private int llamadas;

    private final SeguimientosService servicio = new SeguimientosService() {

        @Override
        public List<SolicitudPrueba> listarMisSeguimientos(Usuario usuario) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<RevisionPeriodica> listarMisRevisiones(Usuario usuario) {
            llamadas++;
            if (fallar) {
                throw new IllegalStateException("caido");
            }
            return revisiones;
        }
    };

    @BeforeEach
    void preparar() {

        revisiones.add(new RevisionPeriodica(5, 30, 1, 2,
                LocalDateTime.of(2026, 12, 10, 9, 30), 8L, RevisionPeriodica.Estado.CITADA));
        revisiones.add(new RevisionPeriodica(5, 30, 2, 2,
                null, null, RevisionPeriodica.Estado.PREVISTA));
    }

    private PantallaRevisionesPeriodicas crear(Usuario usuario) throws Exception {

        PantallaRevisionesPeriodicas[] pantalla = new PantallaRevisionesPeriodicas[1];

        SwingUtilities.invokeAndWait(() ->
                pantalla[0] = new PantallaRevisionesPeriodicas(servicio, usuario));

        return pantalla[0];
    }

    @Test
    void muestraLasRevisiones() throws Exception {

        var pantalla = crear(PACIENTE);
        JTable tabla = buscar(pantalla, "tablaRevisiones", JTable.class);

        assertEquals(2, tabla.getRowCount());
        assertEquals(30L, tabla.getValueAt(0, 0));
        assertEquals("1 de 2", tabla.getValueAt(0, 1));
        assertEquals("10/12/2026 09:30", tabla.getValueAt(0, 2));
        assertEquals("Citada", tabla.getValueAt(0, 3));
        assertEquals("2 de 2", tabla.getValueAt(1, 1));
        assertEquals("", tabla.getValueAt(1, 2));
        assertEquals("Prevista", tabla.getValueAt(1, 3));
        assertFalse(tabla.isCellEditable(0, 0));
        assertEquals("", texto(pantalla));
    }

    @Test
    void estadosLegibles() {

        assertEquals("Pendiente de cita",
                PantallaRevisionesPeriodicas.estado(RevisionPeriodica.Estado.PENDIENTE_CITA));
        assertEquals("Realizada",
                PantallaRevisionesPeriodicas.estado(RevisionPeriodica.Estado.REALIZADA));
    }

    @Test
    void listaVacia() throws Exception {

        revisiones.clear();

        assertEquals("No tienes revisiones periodicas", texto(crear(PACIENTE)));
    }

    @Test
    void errorAlCargar() throws Exception {

        fallar = true;

        assertEquals("Error: no se pudieron cargar las revisiones periodicas",
                texto(crear(PACIENTE)));
    }

    @Test
    void soloParaPacientes() throws Exception {

        var pantalla = crear(new Usuario("medico1", Rol.MEDICO));

        assertEquals("Esta pantalla es solo para pacientes", texto(pantalla));
        assertEquals(0, llamadas);
    }

    @Test
    void servicioObligatorio() {

        assertThrows(IllegalArgumentException.class,
                () -> new PantallaRevisionesPeriodicas(null, PACIENTE));
    }

    private static String texto(Container pantalla) {
        return buscar(pantalla, "mensajeRevisiones", JLabel.class).getText();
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
