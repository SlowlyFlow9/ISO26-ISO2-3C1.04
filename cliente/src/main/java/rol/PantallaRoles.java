package rol;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.GridLayout;
import java.util.List;
import java.util.function.Predicate;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

import paciente.Rol;
import paciente.Usuario;

/** CU38: pantalla de gestión de roles. */
public class PantallaRoles extends JPanel {

    private static final long serialVersionUID = 1L;

    private final RolesService servicio;
    private final Usuario usuario;
    private final Predicate<RolSistema> confirmar;

    private final JTextField nombre = new JTextField(24);
    private final JTextField descripcion = new JTextField(24);

    private final JButton nuevo = new JButton("Nuevo");
    private final JButton guardar = new JButton("Crear rol");
    private final JButton desactivar = new JButton("Desactivar");
    private final JButton actualizar = new JButton("Actualizar");

    private final JLabel mensaje = new JLabel(" ");

    private final DefaultTableModel modelo =
            new DefaultTableModel(
                    new Object[]{
                        "ID", "Nombre", "Descripción",
                        "Tipo", "Estado", "Modificado por",
                        "Fecha de modificación"
                    }, 0) {

        private static final long serialVersionUID = 1L;

        @Override
        public boolean isCellEditable(int fila, int columna) {
            return false;
        }
    };

    private final JTable tabla = new JTable(modelo);

    private List<RolSistema> roles = List.of();
    private RolSistema seleccionado;

    public PantallaRoles(
            RolesService servicio, Usuario usuario) {

        this(servicio, usuario, null);
    }

    // Permite sustituir la confirmación en las pruebas.
    PantallaRoles(RolesService servicio, Usuario usuario,
            Predicate<RolSistema> confirmar) {

        if (servicio == null) {
            throw new IllegalArgumentException(
                    "El servicio es obligatorio");
        }

        this.servicio = servicio;
        this.usuario = usuario;

        this.confirmar = confirmar == null
                ? this::confirmarDesactivacion
                : confirmar;

        construir();

        if (disponiblePara(usuario)) {
            cargar();
        } else {
            mostrarError(
                    "Solo el administrador puede gestionar roles");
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
        descripcion.setName("descripcion");

        JPanel formulario = new JPanel(
                new GridLayout(0, 2, 6, 6));

        formulario.add(new JLabel("Nombre"));
        formulario.add(nombre);
        formulario.add(new JLabel("Descripción"));
        formulario.add(descripcion);

        add(formulario, BorderLayout.NORTH);

        tabla.setName("tabla");
        tabla.setSelectionMode(
                ListSelectionModel.SINGLE_SELECTION);

        tabla.getSelectionModel()
                .addListSelectionListener(evento -> {

                    if (!evento.getValueIsAdjusting()) {
                        mostrarSeleccionado();
                    }
                });

        add(new JScrollPane(tabla), BorderLayout.CENTER);

        nuevo.setName("nuevo");
        guardar.setName("guardar");
        desactivar.setName("desactivar");
        actualizar.setName("actualizar");

        nuevo.addActionListener(e -> nuevo());
        guardar.addActionListener(e -> guardar());
        desactivar.addActionListener(e -> desactivar());
        actualizar.addActionListener(e -> cargar());

        JPanel botones = new JPanel();

        botones.add(nuevo);
        botones.add(guardar);
        botones.add(desactivar);
        botones.add(actualizar);

        JPanel pie = new JPanel(new BorderLayout());

        pie.add(botones, BorderLayout.NORTH);
        pie.add(mensaje, BorderLayout.SOUTH);

        add(pie, BorderLayout.SOUTH);

        actualizarBotones();
    }

    private boolean cargar() {

        try {
            List<RolSistema> resultado =
                    List.copyOf(servicio.listar(usuario));

            limpiarSeleccion();

            roles = resultado;

            modelo.setRowCount(0);

            for (RolSistema rol : roles) {

                modelo.addRow(new Object[]{
                    rol.id(),
                    rol.nombre(),
                    rol.descripcion(),
                    rol.basico() ? "Básico" : "Personalizado",
                    rol.activo() ? "Activo" : "Inactivo",
                    rol.modificadoPor(),
                    rol.fechaModificacion()
                });
            }

            mostrarMensaje(
                    roles.size() + " rol(es) registrado(s)");

            actualizarBotones();

            return true;

        } catch (Exception e) {

            mostrarError(e.getMessage());

            return false;
        }
    }

    private void mostrarSeleccionado() {

        int fila = tabla.getSelectedRow();

        if (fila >= 0 && fila < roles.size()) {

            seleccionado = roles.get(fila);

            nombre.setText(seleccionado.nombre());
            descripcion.setText(seleccionado.descripcion());

        } else {

            seleccionado = null;

            nombre.setText("");
            descripcion.setText("");
        }

        actualizarBotones();
    }

    private void nuevo() {

        limpiarSeleccion();

        mostrarMensaje("Introduce los datos del nuevo rol");
    }

    private void limpiarSeleccion() {

        tabla.clearSelection();

        seleccionado = null;

        nombre.setText("");
        descripcion.setText("");

        actualizarBotones();
    }

    private void guardar() {

        try {
            DatosRol datos = ValidadorRol.validar(
                    nombre.getText(),
                    descripcion.getText());

            boolean creando = seleccionado == null;

            if (creando) {

                servicio.crear(usuario, datos);

            } else {

                servicio.modificar(
                        usuario, seleccionado.id(), datos);
            }

            limpiarSeleccion();

            if (cargar()) {
                mostrarMensaje(creando
                        ? "Rol creado correctamente"
                        : "Rol modificado correctamente");
            } else {
                mostrarError(
                        "Rol guardado, pero no se pudo actualizar el listado");
            }

        } catch (Exception e) {

            mostrarError(e.getMessage());
        }
    }

    private void desactivar() {

        if (seleccionado == null
                || seleccionado.basico()
                || !seleccionado.activo()
                || !confirmar.test(seleccionado)) {

            return;
        }

        try {
            servicio.desactivar(
                    usuario, seleccionado.id());

            limpiarSeleccion();

            if (cargar()) {
                mostrarMensaje("Rol desactivado correctamente");
            } else {
                mostrarError(
                        "Rol desactivado, pero no se pudo actualizar el listado");
            }

        } catch (Exception e) {

            mostrarError(e.getMessage());
        }
    }

    private boolean confirmarDesactivacion(RolSistema rol) {

        return JOptionPane.showConfirmDialog(
                this,
                "¿Quieres desactivar el rol " + rol.nombre() + "?",
                "Confirmar desactivación",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE)
                == JOptionPane.YES_OPTION;
    }

    private void actualizarBotones() {

        boolean protegido = seleccionado != null
                && seleccionado.basico();

        nombre.setEditable(!protegido);
        descripcion.setEditable(!protegido);

        guardar.setEnabled(!protegido);

        guardar.setText(seleccionado == null
                ? "Crear rol" : "Guardar cambios");

        desactivar.setEnabled(seleccionado != null
                && !protegido
                && seleccionado.activo());
    }

    private void mostrarMensaje(String texto) {

        mensaje.setForeground(Color.BLACK);
        mensaje.setText(texto);
    }

    private void mostrarError(String texto) {

        mensaje.setForeground(Color.RED);

        mensaje.setText("Error: "
                + (texto == null
                        ? "No se pudo completar la operación"
                        : texto));
    }
}