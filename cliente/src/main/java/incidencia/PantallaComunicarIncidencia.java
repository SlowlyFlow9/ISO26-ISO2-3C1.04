package incidencia;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.util.List;
import java.util.concurrent.ExecutionException;

import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingWorker;

import cita.Cita;
import cita.CitasService;
import paciente.Rol;
import paciente.Usuario;

/**
 * CU07: Formulario para comunicar incidencias
 */

public class PantallaComunicarIncidencia extends JPanel {

    private final IncidenciasPacienteService servicio;
    private final CitasService servicioCitas;
    private final Usuario usuario;
    private final boolean asincrono;

    private boolean enviando;

    private final JTextArea descripcion =
            new JTextArea(7, 35);

    private final JComboBox<Cita> listaCitas =
            new JComboBox<>();

    private final JButton botonComunicar =
            new JButton("Comunicar incidencia");

    private final JLabel mensaje = new JLabel();

    public PantallaComunicarIncidencia(
            IncidenciasPacienteService servicio,
            CitasService servicioCitas,
            Usuario usuario) {

        this(servicio, servicioCitas, usuario, false);
    }

    public PantallaComunicarIncidencia(
            IncidenciasPacienteService servicio,
            CitasService servicioCitas,
            Usuario usuario,
            boolean asincrono) {

        if (servicio == null || servicioCitas == null) {
            throw new IllegalArgumentException(
                    "Los servicios son obligatorios");
        }

        this.servicio = servicio;
        this.servicioCitas = servicioCitas;
        this.usuario = usuario;
        this.asincrono = asincrono;

        construir();

        if (disponiblePara(usuario)) {
            cargarCitas();
        } else {
            descripcion.setEditable(false);
            listaCitas.setEnabled(false);
            botonComunicar.setEnabled(false);
            mensaje.setText(
                    "Esta pantalla es solo para pacientes");
        }
    }

    public static boolean disponiblePara(
            Usuario usuario) {

        return usuario != null
                && usuario.rol() == Rol.PACIENTE;
    }

    private void construir() {

        setLayout(new BorderLayout(10, 10));

        add(new JLabel("Comunicar una incidencia"),
                BorderLayout.NORTH);

        JPanel formulario = new JPanel(
                new BorderLayout(10, 10));

        descripcion.setName("descripcionIncidencia");
        descripcion.setLineWrap(true);
        descripcion.setWrapStyleWord(true);

        JPanel zonaDescripcion = new JPanel(
                new BorderLayout(5, 5));

        zonaDescripcion.add(
                new JLabel("Describe la incidencia:"),
                BorderLayout.NORTH);

        zonaDescripcion.add(
                new JScrollPane(descripcion),
                BorderLayout.CENTER);

        formulario.add(
                zonaDescripcion, BorderLayout.CENTER);

        JPanel zonaCita = new JPanel(
                new BorderLayout(5, 5));

        zonaCita.add(
                new JLabel("Cita relacionada (opcional):"),
                BorderLayout.NORTH);

        listaCitas.setName("listaCitasIncidencia");

        listaCitas.addItem(null);

        listaCitas.setRenderer(
                new DefaultListCellRenderer() {

            @Override
            public Component getListCellRendererComponent(
                    JList<?> lista,
                    Object valor,
                    int indice,
                    boolean seleccionado,
                    boolean foco) {

                String texto;

                if (valor instanceof Cita cita) {
                    texto = "Cita " + cita.getId()
                            + " - " + cita.getFechaHora();
                } else {
                    texto = "Sin cita relacionada";
                }

                return super.getListCellRendererComponent(
                        lista, texto, indice,
                        seleccionado, foco);
            }
        });

        zonaCita.add(
                listaCitas, BorderLayout.CENTER);

        formulario.add(zonaCita, BorderLayout.SOUTH);
        add(formulario, BorderLayout.CENTER);

        JPanel inferior = new JPanel(
                new BorderLayout());

        mensaje.setName("mensajeIncidencia");
        inferior.add(mensaje, BorderLayout.CENTER);

        JPanel botones = new JPanel(
                new FlowLayout(FlowLayout.RIGHT));

        botonComunicar.setName(
                "botonComunicarIncidencia");

        botonComunicar.addActionListener(
                e -> comunicar());

        botones.add(botonComunicar);
        inferior.add(botones, BorderLayout.EAST);

        add(inferior, BorderLayout.SOUTH);
    }

    private void cargarCitas() {

        if (asincrono) {

            new SwingWorker<List<Cita>, Void>() {

                @Override
                protected List<Cita> doInBackground()
                        throws Exception {

                    return servicioCitas.listarMisCitas(usuario);
                }

                @Override
                protected void done() {

                    try {
                        mostrarCitas(get());

                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        mostrarErrorCitas();

                    } catch (ExecutionException e) {
                        mostrarErrorCitas();
                    }
                }

            }.execute();

        } else {

            try {
                mostrarCitas(
                        servicioCitas.listarMisCitas(usuario));

            } catch (Exception e) {
                mostrarErrorCitas();
            }
        }
    }

    private void mostrarCitas(List<Cita> citas) {

        listaCitas.removeAllItems();
        listaCitas.addItem(null);

        if (citas != null) {

            for (Cita cita : citas) {
                listaCitas.addItem(cita);
            }
        }

        listaCitas.setSelectedIndex(0);
    }

    private void mostrarErrorCitas() {

        mensaje.setText(
                "No se pudieron cargar las citas. "
                + "Puedes comunicar una incidencia sin cita.");
    }

    public void comunicar() {

        if (enviando || !disponiblePara(usuario)) {
            return;
        }

        String texto = descripcion.getText().trim();

        if (texto.isEmpty()) {
            mensaje.setText(
                    "Error: la descripcion es obligatoria");
            return;
        }

        Cita seleccionada =
                (Cita) listaCitas.getSelectedItem();

        Long citaId = seleccionada == null
                ? null
                : seleccionada.getId();

        DatosIncidenciaPaciente datos =
                new DatosIncidenciaPaciente(texto, citaId);

        enviando = true;
        botonComunicar.setEnabled(false);
        mensaje.setText("Enviando incidencia...");

        if (asincrono) {

            new SwingWorker<IncidenciaPaciente, Void>() {

                @Override
                protected IncidenciaPaciente doInBackground()
                        throws Exception {

                    return servicio.comunicarIncidencia(
                            usuario, datos);
                }

                @Override
                protected void done() {

                    try {
                        mostrarResultado(get());

                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        mostrarError(e);

                    } catch (ExecutionException e) {
                        mostrarError(e.getCause());

                    } finally {
                        terminarEnvio();
                    }
                }

            }.execute();

        } else {

            try {
                mostrarResultado(
                        servicio.comunicarIncidencia(
                                usuario, datos));

            } catch (Exception e) {
                mostrarError(e);

            } finally {
                terminarEnvio();
            }
        }
    }

    private void mostrarResultado(
            IncidenciaPaciente incidencia) {

        if (incidencia == null
                || incidencia.id() == null) {

            mostrarError(new IllegalArgumentException(
                    "El servidor no devolvio la incidencia"));
            return;
        }

        mensaje.setText(
                "Incidencia registrada con ID "
                + incidencia.id());

        descripcion.setText("");
        listaCitas.setSelectedIndex(0);
    }

    private void mostrarError(Throwable error) {

        String texto = error == null
                ? null
                : error.getMessage();

        mensaje.setText("Error: "
                + (texto == null
                        ? "No se pudo comunicar la incidencia"
                        : texto));
    }

    private void terminarEnvio() {

        enviando = false;
        botonComunicar.setEnabled(true);
    }
}
