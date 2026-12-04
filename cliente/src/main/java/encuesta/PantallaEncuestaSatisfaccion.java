package encuesta;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;

import cita.Cita;
import paciente.Rol;
import paciente.Usuario;

/**
 * CU08: Hacer encuesta de satisfacción sobre una prueba realizada.
 */

public class PantallaEncuestaSatisfaccion extends JPanel {

    private static final DateTimeFormatter FORMATO_FECHA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final EncuestasService servicio;
    private final Usuario usuario;
    private final boolean asincrono;

    private final List<Cita> pendientes = new ArrayList<>();
    private boolean enviando;

    private final DefaultTableModel modelo = new DefaultTableModel(
            new Object[] {"Cita", "Tipo de prueba", "Fecha"}, 0) {

        @Override
        public boolean isCellEditable(int fila, int columna) {
            return false;
        }
    };

    private final JTable tabla = new JTable(modelo);

    private final JComboBox<Integer> puntuacion = new JComboBox<>(
            new Integer[] {5, 4, 3, 2, 1});

    private final JTextArea comentario = new JTextArea(4, 35);

    private final JButton botonEnviar = new JButton("Enviar encuesta");

    private final JLabel mensaje = new JLabel();

    public PantallaEncuestaSatisfaccion(
            EncuestasService servicio,
            Usuario usuario) {

        this(servicio, usuario, false);
    }

    public PantallaEncuestaSatisfaccion(
            EncuestasService servicio,
            Usuario usuario,
            boolean asincrono) {

        if (servicio == null) {
            throw new IllegalArgumentException(
                    "El servicio es obligatorio");
        }

        this.servicio = servicio;
        this.usuario = usuario;
        this.asincrono = asincrono;

        construir();

        if (disponiblePara(usuario)) {
            cargarPendientes();
        } else {
            tabla.setEnabled(false);
            puntuacion.setEnabled(false);
            comentario.setEditable(false);
            mensaje.setText("Esta pantalla es solo para pacientes");
        }
    }

    public static boolean disponiblePara(Usuario usuario) {

        return usuario != null && usuario.rol() == Rol.PACIENTE;
    }

    private void construir() {

        setLayout(new BorderLayout(10, 10));

        add(new JLabel("Valora una prueba realizada"),
                BorderLayout.NORTH);

        tabla.setName("tablaPruebasPendientes");
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabla.getSelectionModel().addListSelectionListener(
                e -> actualizarBoton());

        puntuacion.setName("puntuacionEncuesta");

        comentario.setName("comentarioEncuesta");
        comentario.setLineWrap(true);
        comentario.setWrapStyleWord(true);

        JPanel formulario = new JPanel(new BorderLayout(5, 5));

        JPanel zonaPuntuacion = new JPanel(
                new FlowLayout(FlowLayout.LEFT));
        zonaPuntuacion.add(new JLabel("Puntuacion (1 a 5):"));
        zonaPuntuacion.add(puntuacion);

        formulario.add(zonaPuntuacion, BorderLayout.NORTH);
        formulario.add(new JLabel("Comentario (opcional):"),
                BorderLayout.CENTER);
        formulario.add(new JScrollPane(comentario), BorderLayout.SOUTH);

        JPanel centro = new JPanel(new BorderLayout(10, 10));
        centro.add(new JScrollPane(tabla), BorderLayout.CENTER);
        centro.add(formulario, BorderLayout.SOUTH);
        add(centro, BorderLayout.CENTER);

        JPanel inferior = new JPanel(new BorderLayout());

        mensaje.setName("mensajeEncuesta");
        inferior.add(mensaje, BorderLayout.CENTER);

        botonEnviar.setName("botonEnviarEncuesta");
        botonEnviar.setEnabled(false);
        botonEnviar.addActionListener(e -> enviar());

        JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        botones.add(botonEnviar);
        inferior.add(botones, BorderLayout.EAST);

        add(inferior, BorderLayout.SOUTH);
    }

    private void cargarPendientes() {

        ejecutar(() -> servicio.listarPendientes(usuario),
                this::mostrarPendientes,
                error -> mensaje.setText(
                        "Error: no se pudieron cargar las pruebas"),
                () -> { });
    }

    private void mostrarPendientes(List<Cita> citas) {

        pendientes.clear();
        modelo.setRowCount(0);

        if (citas != null) {
            pendientes.addAll(citas);
        }

        for (Cita cita : pendientes) {
            modelo.addRow(new Object[] {
                    cita.getId(),
                    cita.getTipoPruebaId(),
                    cita.getFechaHora().format(FORMATO_FECHA)});
        }

        mensaje.setText(pendientes.isEmpty()
                ? "No tienes pruebas pendientes de valorar"
                : "");

        actualizarBoton();
    }

    public void enviar() {

        int fila = tabla.getSelectedRow();

        if (enviando || !disponiblePara(usuario) || fila < 0) {
            return;
        }

        Cita cita = pendientes.get(fila);

        DatosEncuesta datos = new DatosEncuesta(
                cita.getId(),
                (Integer) puntuacion.getSelectedItem(),
                comentario.getText());

        try {
            EncuestasServiceHttp.validar(datos);

        } catch (IllegalArgumentException e) {
            mensaje.setText("Error: " + e.getMessage());
            return;
        }

        enviando = true;
        actualizarBoton();
        mensaje.setText("Enviando encuesta...");

        ejecutar(() -> servicio.responder(usuario, datos),
                encuesta -> mostrarResultado(cita, encuesta),
                this::mostrarError,
                () -> {
                    enviando = false;
                    actualizarBoton();
                });
    }

    private void mostrarResultado(
            Cita cita,
            EncuestaSatisfaccion encuesta) {

        int fila = pendientes.indexOf(cita);

        if (fila >= 0) {
            pendientes.remove(fila);
            modelo.removeRow(fila);
        }

        comentario.setText("");
        puntuacion.setSelectedIndex(0);

        mensaje.setText("Gracias. Encuesta registrada con ID "
                + encuesta.id());
    }

    private void mostrarError(Throwable error) {

        String texto = error == null ? null : error.getMessage();

        mensaje.setText("Error: " + (texto == null
                ? "No se pudo enviar la encuesta"
                : texto));
    }

    private void actualizarBoton() {

        botonEnviar.setEnabled(!enviando
                && disponiblePara(usuario)
                && tabla.getSelectedRow() >= 0);
    }

    /** Ejecuta en segundo plano si es asíncrona; si no, en el mismo hilo (pruebas). */
    private <T> void ejecutar(
            Callable<T> tarea,
            Consumer<T> exito,
            Consumer<Throwable> fallo,
            Runnable alFinal) {

        if (!asincrono) {
            try {
                exito.accept(tarea.call());
            } catch (Exception e) {
                fallo.accept(e);
            } finally {
                alFinal.run();
            }
            return;
        }

        new SwingWorker<T, Void>() {

            @Override
            protected T doInBackground() throws Exception {
                return tarea.call();
            }

            @Override
            protected void done() {
                try {
                    exito.accept(get());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    fallo.accept(e);
                } catch (ExecutionException e) {
                    fallo.accept(e.getCause());
                } finally {
                    alFinal.run();
                }
            }
        }.execute();
    }
}
