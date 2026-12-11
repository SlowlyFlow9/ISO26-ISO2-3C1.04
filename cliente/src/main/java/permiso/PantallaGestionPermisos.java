package permiso;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import java.util.function.Supplier;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;
import rol.DatosRol;
import rol.RolSistema;
import rol.RolesService;
import rol.RolesServiceHttp;
import rol.RolesServiceSimulado;

/**
 * CU39 - Pantalla para que el administrador gestione los permisos de los roles (D-066):
 * lista de roles de CU38, permisos del catalogo como casillas, guardado e historial.
 * Los roles basicos e inactivos se muestran en modo de solo lectura.
 */
public class PantallaGestionPermisos extends JFrame {

    private final PermisosService permisos;
    private final RolesService roles;
    private final Usuario usuario;

    //Catalogo de permisos y sus nombres para el historial
    private List<Permiso> catalogo = List.of();
    private final Map<String, String> nombresPermisos = new HashMap<>();

    //Permisos del rol seleccionado tal como estan guardados
    private Set<String> permisosActuales = Set.of();

    //Lista de roles
    private final ModeloTablaRolesPermisos modelo = new ModeloTablaRolesPermisos();
    private final JTable tabla = new JTable(modelo);

    //Permisos del rol seleccionado
    private final JPanel panelCasillas = new JPanel(new GridLayout(0, 1, 2, 2));
    private final Map<String, JCheckBox> casillas = new LinkedHashMap<>();
    private final JLabel aviso = new JLabel("Selecciona un rol para ver sus permisos");

    //Acciones
    private final JButton actualizar = new JButton("Actualizar");
    private final JButton guardar = new JButton("Guardar permisos");
    private final JButton historial = new JButton("Ver historial");
    private final JLabel estado = new JLabel(" ");

    public PantallaGestionPermisos(PermisosService permisos, RolesService roles, Usuario usuario) {

        super("CU39 - Gestionar permisos");

        if (!disponiblePara(usuario)) {
            throw new IllegalArgumentException(
                    "La pantalla solo esta disponible para el Administrador del Sistema");
        }
        if (permisos == null || roles == null) {
            throw new IllegalArgumentException("Los servicios de permisos y de roles son obligatorios");
        }

        this.permisos = permisos;
        this.roles = roles;
        this.usuario = usuario;

        //Nombres para localizar los componentes en las pruebas de la interfaz
        tabla.setName("tablaRoles");
        aviso.setName("aviso");
        actualizar.setName("actualizar");
        guardar.setName("guardar");
        historial.setName("historial");
        estado.setName("estado");

        // ---- Roles ----
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabla.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) cargarPermisosDelRol();
        });
        actualizar.addActionListener(e -> cargarRoles(null));

        JPanel barraRoles = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        barraRoles.add(actualizar);
        JPanel panelRoles = new JPanel(new BorderLayout(4, 4));
        panelRoles.setBorder(BorderFactory.createTitledBorder("Roles"));
        panelRoles.add(new JScrollPane(tabla), BorderLayout.CENTER);
        panelRoles.add(barraRoles, BorderLayout.SOUTH);

        // ---- Permisos del rol ----
        JPanel panelPermisos = new JPanel(new BorderLayout(4, 4));
        panelPermisos.setBorder(BorderFactory.createTitledBorder("Permisos del rol"));
        panelPermisos.add(aviso, BorderLayout.NORTH);
        panelPermisos.add(new JScrollPane(panelCasillas), BorderLayout.CENTER);

        JSplitPane division = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, panelRoles, panelPermisos);
        division.setResizeWeight(0.5);

        // ---- Acciones ----
        guardar.addActionListener(e -> guardarPermisos());
        historial.addActionListener(e -> verHistorial());
        JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        botones.add(historial);
        botones.add(guardar);

        JPanel inferior = new JPanel(new BorderLayout());
        inferior.setBorder(BorderFactory.createEmptyBorder(0, 10, 6, 10));
        inferior.add(estado, BorderLayout.CENTER);
        inferior.add(botones, BorderLayout.EAST);

        JPanel principal = new JPanel(new BorderLayout(8, 8));
        principal.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        principal.add(division, BorderLayout.CENTER);
        principal.add(inferior, BorderLayout.SOUTH);
        add(principal);

        actualizarControles();
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(980, 560);
        setLocationRelativeTo(null);

        //Al abrir se carga el catalogo y despues los roles
        cargarCatalogo();
    }

    // ---- Carga ----

    private void cargarCatalogo() {
        ejecutar("Cargando el catálogo de permisos...", () -> permisos.consultarCatalogo(usuario), lista -> {
            catalogo = lista;
            nombresPermisos.clear();
            casillas.clear();
            panelCasillas.removeAll();
            for (Permiso permiso : catalogo) {
                nombresPermisos.put(permiso.codigo(), permiso.nombre());
                JCheckBox casilla = new JCheckBox(permiso.nombre());
                casilla.setName("permiso_" + permiso.codigo());
                casilla.setToolTipText(permiso.descripcion());
                casilla.addActionListener(e -> actualizarControles());
                casillas.put(permiso.codigo(), casilla);
                panelCasillas.add(casilla);
            }
            panelCasillas.revalidate();
            panelCasillas.repaint();
            cargarRoles(null);
        }, "No se ha podido cargar el catálogo de permisos");
    }

    //Consulta los roles de CU38; despues selecciona el indicado si sigue en la tabla
    private void cargarRoles(Long seleccionar) {
        ejecutar("Cargando roles...", this::listarRoles, lista -> {
            modelo.setRoles(lista);
            int fila = seleccionar == null ? -1 : modelo.filaDe(seleccionar);
            if (fila >= 0) {
                tabla.setRowSelectionInterval(fila, fila);
            } else {
                tabla.clearSelection();
                mostrarPermisos(null, Set.of());
            }
            estado.setText(lista.size() + " rol(es)");
        }, "No se han podido cargar los roles");
    }

    //RolesService de CU38 declara SinPermisoException; aqui se trata como el resto de errores de permiso
    private List<RolSistema> listarRoles() {
        try {
            return roles.listar(usuario);
        } catch (SinPermisoException e) {
            throw new SecurityException("No tienes permiso para gestionar permisos.", e);
        }
    }

    private RolSistema seleccionado() {
        return modelo.getRol(tabla.getSelectedRow());
    }

    private void cargarPermisosDelRol() {
        RolSistema rol = seleccionado();
        if (rol == null) {
            mostrarPermisos(null, Set.of());
            return;
        }
        ejecutar("Cargando los permisos del rol...", () -> permisos.consultarPermisosDeRol(usuario, rol.id()),
                lista -> {
                    //Si mientras tanto se ha seleccionado otro rol, se ignora la respuesta
                    if (seleccionado() != null && seleccionado().id() == rol.id()) {
                        mostrarPermisos(rol, new LinkedHashSet<>(lista));
                        estado.setText(lista.size() + " permiso(s) del rol " + rol.nombre());
                    }
                }, "No se han podido cargar los permisos del rol");
    }

    //Marca las casillas del rol y las bloquea si el rol no se puede modificar
    private void mostrarPermisos(RolSistema rol, Set<String> asignados) {
        permisosActuales = Set.copyOf(asignados);
        for (Map.Entry<String, JCheckBox> casilla : casillas.entrySet()) {
            casilla.getValue().setSelected(asignados.contains(casilla.getKey()));
        }
        if (rol == null) {
            aviso.setText("Selecciona un rol para ver sus permisos");
        } else if (rol.basico()) {
            aviso.setText("Rol básico: sus permisos son fijos y no se pueden modificar");
        } else if (!rol.activo()) {
            aviso.setText("Rol inactivo: sus permisos no se pueden modificar");
        } else {
            aviso.setText("Marca los permisos del rol " + rol.nombre() + " y pulsa Guardar permisos");
        }
        actualizarControles();
    }

    private Set<String> permisosMarcados() {
        Set<String> marcados = new LinkedHashSet<>();
        for (Map.Entry<String, JCheckBox> casilla : casillas.entrySet()) {
            if (casilla.getValue().isSelected()) marcados.add(casilla.getKey());
        }
        return marcados;
    }

    //Casillas editables solo en roles modificables; Guardar solo con cambios
    private void actualizarControles() {
        RolSistema rol = seleccionado();
        boolean modificable = ValidadorPermisos.modificable(rol);
        for (JCheckBox casilla : casillas.values()) casilla.setEnabled(modificable);
        guardar.setEnabled(modificable && !permisosMarcados().equals(permisosActuales));
        historial.setEnabled(rol != null);
    }

    // ---- Guardar ----

    private void guardarPermisos() {
        RolSistema rol = seleccionado();
        Set<String> marcados = permisosMarcados();

        //La interfaz solo valida el formato (D-013)
        List<String> errores = ValidadorPermisos.validar(rol, permisosActuales, marcados);
        if (!errores.isEmpty()) {
            error(String.join("\n", errores));
            return;
        }

        DatosPermisos datos = new DatosPermisos(List.copyOf(marcados));
        ejecutar("Guardando los permisos...", () -> permisos.asignarPermisos(usuario, rol.id(), datos), guardados -> {
            confirmar("Permisos del rol " + rol.nombre() + " guardados: " + guardados.size() + " permiso(s).");
            mostrarPermisos(rol, new LinkedHashSet<>(guardados));
            estado.setText(guardados.size() + " permiso(s) del rol " + rol.nombre());
        }, "No se han guardado los permisos");
    }

    // ---- Historial ----

    private void verHistorial() {
        RolSistema rol = seleccionado();
        if (rol == null) return;

        ejecutar("Consultando el historial...", () -> permisos.consultarHistorial(usuario, rol.id()), cambios -> {
            JTextArea texto = new JTextArea(
                    ModeloTablaRolesPermisos.textoHistorial(rol.nombre(), cambios, nombresPermisos), 14, 50);
            texto.setName("textoHistorial");
            texto.setEditable(false);
            texto.setLineWrap(true);
            texto.setWrapStyleWord(true);
            texto.setCaretPosition(0);
            JOptionPane.showMessageDialog(this, new JScrollPane(texto),
                    "Historial de permisos", JOptionPane.INFORMATION_MESSAGE);
            estado.setText(cambios.size() + " cambio(s) de permisos");
        }, "No se ha podido consultar el historial");
    }

    // ---- Utilidades ----

    //Ejecuta una llamada al servicio sin bloquear la ventana y trata el resultado o el error
    private <T> void ejecutar(String mensaje, Supplier<T> llamada, Consumer<T> alTerminar, String mensajeFallo) {

        estado.setText(mensaje);
        setControlesActivos(false);

        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() {
                return llamada.get();
            }

            @Override
            protected void done() {
                setControlesActivos(true);
                try {
                    alTerminar.accept(get());
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    estado.setText(mensajeFallo);
                } catch (ExecutionException ex) {
                    estado.setText(mensajeFallo);
                    error(mensajeError(ex.getCause()));
                }
            }
        }.execute();
    }

    private void setControlesActivos(boolean activos) {
        actualizar.setEnabled(activos);
        tabla.setEnabled(activos);
        if (activos) {
            actualizarControles();
        } else {
            guardar.setEnabled(false);
            historial.setEnabled(false);
            for (JCheckBox casilla : casillas.values()) casilla.setEnabled(false);
        }
    }

    private static String mensajeError(Throwable causa) {
        if (causa == null || causa.getMessage() == null) return "Error desconocido";
        return causa.getMessage();
    }

    private void confirmar(String mensaje) {
        JOptionPane.showMessageDialog(this, mensaje, "Gestión de permisos", JOptionPane.INFORMATION_MESSAGE);
    }

    private void error(String mensaje) {
        JOptionPane.showMessageDialog(this, mensaje, "Error en la gestión de permisos", JOptionPane.ERROR_MESSAGE);
    }

    //Solo el administrador puede gestionar permisos (D-016)
    public static boolean disponiblePara(Usuario usuario) {
        return usuario != null && usuario.rol() == Rol.ADMINISTRADOR;
    }

    /**
     * Inicia la pantalla. Argumentos opcionales: ROL URL.
     * Sin URL se usan los servicios simulados con un rol personalizado activo y otro inactivo.
     */
    public static void main(String[] args) throws SinPermisoException {

        Rol rolUsuario = args.length > 0 ? Rol.valueOf(args[0]) : Rol.ADMINISTRADOR;
        Usuario usuario = new Usuario(System.getProperty("user.name"), rolUsuario);

        if (!disponiblePara(usuario)) {
            JOptionPane.showMessageDialog(null, "Solo el Administrador del Sistema puede gestionar permisos",
                    "Sin permiso", JOptionPane.ERROR_MESSAGE);
            return;
        }

        PermisosService servicioPermisos;
        RolesService servicioRoles;
        if (args.length > 1) {
            servicioRoles = new RolesServiceHttp(args[1]);
            servicioPermisos = new PermisosServiceHttp(args[1]);
        } else {
            RolesServiceSimulado simulado = new RolesServiceSimulado();
            RolSistema tecnico = simulado.crear(usuario, new DatosRol("Técnico de rayos", "Realiza las pruebas"));
            RolSistema antiguo = simulado.crear(usuario, new DatosRol("Becario", "Rol antiguo"));
            simulado.desactivar(usuario, antiguo.id());
            servicioRoles = simulado;
            servicioPermisos = new PermisosServiceSimulado(simulado)
                    .conPermisos(tecnico.id(), List.of("PRUEBAS_REALIZAR"));
        }

        PermisosService permisosFinal = servicioPermisos;
        RolesService rolesFinal = servicioRoles;
        SwingUtilities.invokeLater(() ->
                new PantallaGestionPermisos(permisosFinal, rolesFinal, usuario).setVisible(true));
    }
}
