package agenda;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.JButton;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;

import paciente.Rol;
import paciente.Usuario;

class PantallaAgendasRealizacionTest {

    private static final Usuario MEDICO =
            new Usuario("Juan", Rol.MEDICO, 1L);

    /** Subclase para capturar mensajes y errores sin abrir JOptionPane. */
    private static class PantallaTestable extends PantallaAgendasRealizacion {
        final List<String> mensajes = new ArrayList<>();
        final List<String> errores = new ArrayList<>();

        PantallaTestable(AgendasRealizacionService servicio, Usuario usuario) {
            super(servicio, usuario);
        }

        @Override
        protected void mensaje(String texto) {
            mensajes.add(texto);
        }

        @Override
        protected void error(String texto) {
            errores.add(texto);
        }
    }

    private PantallaTestable crearPantalla(AgendasRealizacionService servicio)
            throws Exception {
        AtomicReference<PantallaTestable> ref = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() ->
                ref.set(new PantallaTestable(servicio, MEDICO)));
        return ref.get();
    }

    private JButton buscarBoton(Container contenedor, String texto) {
        for (Component componente : contenedor.getComponents()) {
            if (componente instanceof JButton boton
                    && texto.equals(boton.getText())) {
                return boton;
            }
            if (componente instanceof Container hijo) {
                JButton encontrado = buscarBoton(hijo, texto);
                if (encontrado != null) {
                    return encontrado;
                }
            }
        }
        return null;
    }

    private JTable buscarTabla(Container contenedor) {
        for (Component componente : contenedor.getComponents()) {
            if (componente instanceof JTable tabla) {
                return tabla;
            }
            if (componente instanceof Container hijo) {
                JTable encontrada = buscarTabla(hijo);
                if (encontrada != null) {
                    return encontrada;
                }
            }
        }
        return null;
    }

    private List<JTextField> buscarCampos(Container contenedor) {
        List<JTextField> resultado = new ArrayList<>();
        for (Component componente : contenedor.getComponents()) {
            if (componente instanceof JTextField campo) {
                resultado.add(campo);
            }
            if (componente instanceof Container hijo) {
                resultado.addAll(buscarCampos(hijo));
            }
        }
        return resultado;
    }

    @Test
    void soloPermiteAccesoAMedicosIdentificadosYServicioObligatorio() {
        assertTrue(PantallaAgendasRealizacion.disponiblePara(MEDICO));
        assertFalse(PantallaAgendasRealizacion.disponiblePara(null));
        assertFalse(PantallaAgendasRealizacion.disponiblePara(
                new Usuario("Juan", Rol.PACIENTE, 1L)));
        assertFalse(PantallaAgendasRealizacion.disponiblePara(
                new Usuario("Juan", Rol.MEDICO)));
        assertFalse(PantallaAgendasRealizacion.disponiblePara(
                new Usuario("Juan", Rol.MEDICO, 0L)));

        assertThrows(IllegalArgumentException.class,
                () -> new PantallaAgendasRealizacion(null, MEDICO));
        assertThrows(IllegalArgumentException.class,
                () -> new PantallaAgendasRealizacion(
                        new AgendasServiceSimulado(),
                        new Usuario("Juan", Rol.PACIENTE, 1L)));
    }

    @Test
    void muestraSoloDatosDeAgendaYAccionesDeGestion() throws Exception {
        AgendasServiceSimulado servicio = new AgendasServiceSimulado();
        AgendaMedica agenda = new AgendaMedica();
        agenda.setFecha(LocalDate.of(2026, 11, 17));
        agenda.setHoraInicio(LocalTime.of(8, 0));
        agenda.setHoraFin(LocalTime.of(15, 0));
        servicio.crearPropia(MEDICO, agenda);

        PantallaTestable pantalla = crearPantalla(servicio);
        JTable tabla = buscarTabla(pantalla);

        assertNotNull(tabla);
        assertEquals(1, tabla.getRowCount());
        assertFalse(tabla.isCellEditable(0, 0));
        assertEquals(4, buscarCampos(pantalla).size());
        assertEquals("Fecha", tabla.getColumnName(1));
        assertNotNull(buscarBoton(pantalla, "Crear"));
        assertNotNull(buscarBoton(pantalla, "Modificar"));
        assertNotNull(buscarBoton(pantalla, "Eliminar"));
        assertNotNull(buscarBoton(pantalla, "Actualizar"));
    }

    @Test
    void crearAgendaValidaYConErroresDeFormulario() throws Exception {
        AgendasServiceSimulado servicio = new AgendasServiceSimulado();
        PantallaTestable pantalla = crearPantalla(servicio);
        List<JTextField> campos = buscarCampos(pantalla);
        JButton crear = buscarBoton(pantalla, "Crear");
        JTable tabla = buscarTabla(pantalla);

        // 1. Creación válida
        SwingUtilities.invokeAndWait(() -> {
            campos.get(0).setText("2026-12-10");
            campos.get(1).setText("09:00");
            campos.get(2).setText("14:00");
            campos.get(3).setText("Consulta mañana");
            crear.doClick();
        });

        assertEquals(1, tabla.getRowCount());
        assertTrue(pantalla.mensajes.contains("Agenda creada correctamente"));

        // 2. Error de formato de fecha
        SwingUtilities.invokeAndWait(() -> {
            campos.get(0).setText("fecha-invalida");
            crear.doClick();
        });
        assertFalse(pantalla.errores.isEmpty());

        // 3. Error de validación (hora fin anterior a hora inicio)
        int erroresAntes = pantalla.errores.size();
        SwingUtilities.invokeAndWait(() -> {
            campos.get(0).setText("2026-12-11");
            campos.get(1).setText("15:00");
            campos.get(2).setText("08:00");
            crear.doClick();
        });
        assertTrue(pantalla.errores.size() > erroresAntes);
    }

    @Test
    void modificarAgendaSinSeleccionConSeleccionYConError() throws Exception {
        AgendasServiceSimulado servicio = new AgendasServiceSimulado();
        AgendaMedica agenda = new AgendaMedica();
        agenda.setFecha(LocalDate.of(2026, 12, 1));
        agenda.setHoraInicio(LocalTime.of(8, 0));
        agenda.setHoraFin(LocalTime.of(12, 0));
        servicio.crearPropia(MEDICO, agenda);

        PantallaTestable pantalla = crearPantalla(servicio);
        List<JTextField> campos = buscarCampos(pantalla);
        JButton modificar = buscarBoton(pantalla, "Modificar");
        JTable tabla = buscarTabla(pantalla);

        // Sin seleccionar fila
        SwingUtilities.invokeAndWait(modificar::doClick);
        assertTrue(pantalla.errores.contains("Seleccione una agenda"));

        // Seleccionando fila y datos válidos
        SwingUtilities.invokeAndWait(() -> {
            tabla.setRowSelectionInterval(0, 0);
            campos.get(0).setText("2026-12-02");
            campos.get(1).setText("10:00");
            campos.get(2).setText("13:00");
            campos.get(3).setText("Actualizada");
            modificar.doClick();
        });
        assertTrue(pantalla.mensajes.contains("Agenda modificada correctamente"));
        assertEquals(LocalDate.of(2026, 12, 2), tabla.getValueAt(0, 1));

        // Seleccionando fila con datos inválidos
        int erroresAntes = pantalla.errores.size();
        SwingUtilities.invokeAndWait(() -> {
            tabla.setRowSelectionInterval(0, 0);
            campos.get(0).setText("mal-formato");
            modificar.doClick();
        });
        assertTrue(pantalla.errores.size() > erroresAntes);
    }

    @Test
    void eliminarAgendaSinSeleccionYConSeleccion() throws Exception {
        AgendasServiceSimulado servicio = new AgendasServiceSimulado();
        AgendaMedica agenda = new AgendaMedica();
        agenda.setFecha(LocalDate.of(2026, 12, 5));
        agenda.setHoraInicio(LocalTime.of(9, 0));
        agenda.setHoraFin(LocalTime.of(11, 0));
        servicio.crearPropia(MEDICO, agenda);

        PantallaTestable pantalla = crearPantalla(servicio);
        JButton eliminar = buscarBoton(pantalla, "Eliminar");
        JButton actualizar = buscarBoton(pantalla, "Actualizar");
        JTable tabla = buscarTabla(pantalla);

        // Sin selección
        SwingUtilities.invokeAndWait(eliminar::doClick);
        assertTrue(pantalla.errores.contains("Seleccione una agenda"));

        // Con selección
        SwingUtilities.invokeAndWait(() -> {
            tabla.setRowSelectionInterval(0, 0);
            eliminar.doClick();
        });
        assertTrue(pantalla.mensajes.contains("Agenda eliminada correctamente"));

        // Botón actualizar
        SwingUtilities.invokeAndWait(actualizar::doClick);
        // Botón actualizar (baja lógica: sigue en la tabla con Activa = false)
        SwingUtilities.invokeAndWait(actualizar::doClick);
        assertEquals(1, tabla.getRowCount());
        assertEquals(false, tabla.getValueAt(0, 4));
    }

    @Test
    void manejaErroresDelServicioAlActualizarYEliminar() throws Exception {
        AgendasServiceSimulado servicioConFallo = new AgendasServiceSimulado() {
            boolean fallarListar = false;

            @Override
            public List<AgendaMedica> listarPropias(Usuario usuario)
                    throws paciente.SinPermisoException {
                if (fallarListar) {
                    throw new RuntimeException("Error al listar");
                }
                return super.listarPropias(usuario);
            }

            @Override
            public void eliminarPropia(Usuario usuario, long id) {
                fallarListar = true;
                throw new RuntimeException("Error al eliminar");
            }
        };

        AgendaMedica agenda = new AgendaMedica();
        agenda.setFecha(LocalDate.of(2026, 12, 6));
        agenda.setHoraInicio(LocalTime.of(9, 0));
        agenda.setHoraFin(LocalTime.of(11, 0));
        servicioConFallo.crearPropia(MEDICO, agenda);

        PantallaTestable pantalla = crearPantalla(servicioConFallo);
        JTable tabla = buscarTabla(pantalla);
        JButton eliminar = buscarBoton(pantalla, "Eliminar");
        JButton actualizar = buscarBoton(pantalla, "Actualizar");

        SwingUtilities.invokeAndWait(() -> {
            tabla.setRowSelectionInterval(0, 0);
            eliminar.doClick();
        });
        assertTrue(pantalla.errores.contains("Error al eliminar"));

        SwingUtilities.invokeAndWait(actualizar::doClick);
        assertTrue(pantalla.errores.contains("Error al listar"));
    }
}