package integracion;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.GridLayout;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

import paciente.Rol;
import paciente.Usuario;

/** CU42: pantalla de configuración de sistemas hospitalarios. */
public class PantallaSistemasHospitalarios extends JPanel {

    private static final long serialVersionUID = 1L;

    private final SistemasHospitalariosService servicio;
    private final Usuario usuario;

    private final JTextField nombre = new JTextField(22);
    private final JTextField tipo = new JTextField(12);
    private final JTextField url = new JTextField(28);
    private final JCheckBox activo = new JCheckBox("Activo");

    private final JButton nuevo = new JButton("Nuevo");
    private final JButton guardar = new JButton("Crear configuración");
    private final JButton actualizar = new JButton("Actualizar");
    private final JLabel mensaje = new JLabel(" ");

    private final DefaultTableModel modelo =
            new DefaultTableModel(
                    new Object[] { "ID", "Nombre", "Tipo", "URL", "Estado" },
                    0) {
                private static final long serialVersionUID = 1L;

                @Override
                public boolean isCellEditable(int fila, int columna) {
                    return false;
                }
            };

    private final JTable tabla = new JTable(modelo);
    private List<SistemaHospitalario> sistemas = List.of();
    private SistemaHospitalario seleccionado;

    public PantallaSistemasHospitalarios(
            SistemasHospitalariosService servicio,
            Usuario usuario) {
        if (servicio == null) {
            throw new IllegalArgumentException(
                    "El servicio es obligatorio");
        }
        this.servicio = servicio;
        this.usuario = usuario;
        construir();

        if (disponiblePara(usuario)) {
            cargar();
        } else {
            mostrarError(
                    "Solo el administrador puede gestionar sistemas hospitalarios");
        }
    }

    public static boolean disponiblePara(Usuario usuario) {
        return usuario != null
                && usuario.rol() == Rol.ADMINISTRADOR;
    }

    private void construir() {
        setLayout(new BorderLayout(8, 8));
        setBorder(new EmptyBorder(10, 10, 10, 10));
        mensaje.setName("mensaje");

        if (!disponiblePara(usuario)) {
            add(mensaje, BorderLayout.CENTER);
            return;
        }

        nombre.setName("nombre");
        tipo.setName("tipo");
        url.setName("url");
        activo.setName("activo");

        JPanel formulario = new JPanel(new GridLayout(0, 2, 6, 6));
        formulario.add(new JLabel("Nombre"));
        formulario.add(nombre);
        formulario.add(new JLabel("Tipo (HIS, RIS, PACS...)"));
        formulario.add(tipo);
        formulario.add(new JLabel("URL (HTTP o HTTPS)"));
        formulario.add(url);
        formulario.add(new JLabel("Estado"));
        formulario.add(activo);
        add(formulario, BorderLayout.NORTH);

        tabla.setName("tabla");
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabla.getSelectionModel().addListSelectionListener(evento -> {
            if (!evento.getValueIsAdjusting()) {
                mostrarSeleccionado();
            }
        });
        add(new JScrollPane(tabla), BorderLayout.CENTER);

        nuevo.setName("nuevo");
        guardar.setName("guardar");
        actualizar.setName("actualizar");
        nuevo.addActionListener(evento -> nuevo());
        guardar.addActionListener(evento -> guardar());
        actualizar.addActionListener(evento -> cargar());

        JPanel botones = new JPanel();
        botones.add(nuevo);
        botones.add(guardar);
        botones.add(actualizar);

        JPanel pie = new JPanel(new BorderLayout());
        pie.add(botones, BorderLayout.NORTH);
        pie.add(mensaje, BorderLayout.SOUTH);
        add(pie, BorderLayout.SOUTH);
        actualizarBotones();
    }

    private boolean cargar() {
        try {
            List<SistemaHospitalario> resultado =
                    List.copyOf(servicio.listar(usuario));
            sistemas = resultado;
            limpiarSeleccion();
            modelo.setRowCount(0);
            for (SistemaHospitalario sistema : sistemas) {
                modelo.addRow(new Object[] {
                        sistema.id(),
                        sistema.nombre(),
                        sistema.tipo(),
                        sistema.url(),
                        sistema.activo() ? "Activo" : "Inactivo"
                });
            }
            mostrarMensaje(sistemas.isEmpty()
                    ? "No hay sistemas hospitalarios configurados"
                    : sistemas.size() + " sistema(s) configurado(s)");
            actualizarBotones();
            return true;
        } catch (Exception e) {
            mostrarError(e.getMessage());
            return false;
        }
    }

    private void mostrarSeleccionado() {
        int fila = tabla.getSelectedRow();
        if (fila >= 0 && fila < sistemas.size()) {
            seleccionado = sistemas.get(fila);
            nombre.setText(seleccionado.nombre());
            tipo.setText(seleccionado.tipo());
            url.setText(seleccionado.url());
            activo.setSelected(seleccionado.activo());
        } else {
            seleccionado = null;
            nombre.setText("");
            tipo.setText("");
            url.setText("");
            activo.setSelected(true);
        }
        actualizarBotones();
    }

    private void nuevo() {
        limpiarSeleccion();
        mostrarMensaje("Introduce los datos del sistema hospitalario");
    }

    private void limpiarSeleccion() {
        tabla.clearSelection();
        seleccionado = null;
        nombre.setText("");
        tipo.setText("");
        url.setText("");
        activo.setSelected(true);
        actualizarBotones();
    }

    private void guardar() {
        try {
            boolean creando = seleccionado == null;
            DatosSistemaHospitalario datos =
                    ValidadorSistemaHospitalario.validar(
                            nombre.getText(),
                            tipo.getText(),
                            url.getText(),
                            creando || activo.isSelected());

            if (creando) {
                servicio.crear(usuario, datos);
            } else {
                servicio.modificar(
                        usuario, seleccionado.id(), datos);
            }

            if (cargar()) {
                mostrarMensaje(creando
                        ? "Configuración creada correctamente"
                        : "Configuración modificada correctamente");
            } else {
                mostrarError(
                        "Configuración guardada, pero no se pudo actualizar el catálogo");
            }
        } catch (Exception e) {
            mostrarError(e.getMessage());
        }
    }

    private void actualizarBotones() {
        guardar.setText(seleccionado == null
                ? "Crear configuración" : "Guardar cambios");
        activo.setEnabled(seleccionado != null);
    }

    private void mostrarMensaje(String texto) {
        mensaje.setForeground(Color.BLACK);
        mensaje.setText(texto);
    }

    private void mostrarError(String texto) {
        mensaje.setForeground(Color.RED);
        mensaje.setText("Error: " + (texto == null
                ? "No se pudo completar la operación" : texto));
    }
}
