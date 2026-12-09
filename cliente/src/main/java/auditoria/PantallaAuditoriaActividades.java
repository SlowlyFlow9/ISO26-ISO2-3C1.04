package auditoria;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.List;
import java.util.concurrent.ExecutionException;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

import paciente.Rol;
import paciente.Usuario;

/**
 * CU40 - Pantalla para que el administrador consulte las actividades de los usuarios (D-067):
 * filtros opcionales por usuario, recurso y fechas, y tabla de la mas reciente a la mas antigua.
 */
public class PantallaAuditoriaActividades extends JFrame {

    private final AuditoriaActividadesService servicio;
    private final Usuario usuario;

    //Filtros
    private final JTextField filtroUsuario = new JTextField(10);
    private final JTextField filtroRecurso = new JTextField(12);
    private final JTextField filtroDesde = new JTextField(9);
    private final JTextField filtroHasta = new JTextField(9);
    private final JButton buscar = new JButton("Buscar");
    private final JButton limpiar = new JButton("Limpiar filtros");

    //Resultados
    private final ModeloTablaActividades modelo = new ModeloTablaActividades();
    private final JTable tabla = new JTable(modelo);
    private final JLabel estado = new JLabel(" ");

    public PantallaAuditoriaActividades(AuditoriaActividadesService servicio, Usuario usuario) {

        super("CU40 - Auditoría de actividades de los usuarios");

        if (!disponiblePara(usuario)) {
            throw new IllegalArgumentException(
                    "La pantalla solo esta disponible para el Administrador del Sistema");
        }
        if (servicio == null) {
            throw new IllegalArgumentException("El servicio de auditoría es obligatorio");
        }

        this.servicio = servicio;
        this.usuario = usuario;

        //Nombres para localizar los componentes en las pruebas de la interfaz
        filtroUsuario.setName("filtroUsuario");
        filtroRecurso.setName("filtroRecurso");
        filtroDesde.setName("filtroDesde");
        filtroHasta.setName("filtroHasta");
        buscar.setName("buscar");
        limpiar.setName("limpiar");
        tabla.setName("tablaActividades");
        estado.setName("estado");

        filtroRecurso.setToolTipText("Por ejemplo /pacientes");
        filtroDesde.setToolTipText("dd/MM/aaaa");
        filtroHasta.setToolTipText("dd/MM/aaaa");

        // ---- Filtros ----
        JPanel filtros = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        filtros.setBorder(BorderFactory.createTitledBorder("Filtros (opcionales)"));
        filtros.add(new JLabel("Usuario"));
        filtros.add(filtroUsuario);
        filtros.add(new JLabel("Recurso"));
        filtros.add(filtroRecurso);
        filtros.add(new JLabel("Desde"));
        filtros.add(filtroDesde);
        filtros.add(new JLabel("Hasta"));
        filtros.add(filtroHasta);
        filtros.add(buscar);
        filtros.add(limpiar);
        buscar.addActionListener(e -> buscarActividades());
        limpiar.addActionListener(e -> limpiarFiltros());

        // ---- Tabla ----
        JPanel resultados = new JPanel(new BorderLayout());
        resultados.setBorder(BorderFactory.createTitledBorder("Actividades de los usuarios"));
        resultados.add(new JScrollPane(tabla), BorderLayout.CENTER);

        JPanel inferior = new JPanel(new BorderLayout());
        inferior.setBorder(BorderFactory.createEmptyBorder(0, 10, 6, 10));
        inferior.add(estado, BorderLayout.CENTER);

        JPanel principal = new JPanel(new BorderLayout(8, 8));
        principal.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        principal.add(filtros, BorderLayout.NORTH);
        principal.add(resultados, BorderLayout.CENTER);
        principal.add(inferior, BorderLayout.SOUTH);
        add(principal);

        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(1000, 520);
        setLocationRelativeTo(null);

        //Al abrir se muestran todas las actividades
        buscarActividades();
    }

    // ---- Buscar ----

    private void buscarActividades() {

        //La interfaz solo valida el formato de las fechas y su orden (D-013)
        List<String> errores = ValidadorFiltroActividades.validar(filtroDesde.getText(), filtroHasta.getText());
        if (!errores.isEmpty()) {
            error(String.join("\n", errores));
            return;
        }
        FiltroActividades filtro = ValidadorFiltroActividades.crearFiltro(filtroUsuario.getText(),
                filtroRecurso.getText(), filtroDesde.getText(), filtroHasta.getText());

        estado.setText("Buscando actividades...");
        setControlesActivos(false);

        new SwingWorker<List<ActividadUsuario>, Void>() {
            @Override
            protected List<ActividadUsuario> doInBackground() {
                return servicio.consultar(usuario, filtro);
            }

            @Override
            protected void done() {
                setControlesActivos(true);
                try {
                    List<ActividadUsuario> lista = get();
                    modelo.setActividades(lista);
                    estado.setText(lista.isEmpty()
                            ? "No hay actividades con esos filtros"
                            : lista.size() + " actividad(es)");
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    estado.setText("No se han podido consultar las actividades");
                } catch (ExecutionException ex) {
                    modelo.setActividades(List.of());
                    estado.setText("No se han podido consultar las actividades");
                    error(mensajeError(ex.getCause()));
                }
            }
        }.execute();
    }

    private void limpiarFiltros() {
        filtroUsuario.setText("");
        filtroRecurso.setText("");
        filtroDesde.setText("");
        filtroHasta.setText("");
        buscarActividades();
    }

    // ---- Utilidades ----

    private void setControlesActivos(boolean activos) {
        buscar.setEnabled(activos);
        limpiar.setEnabled(activos);
    }

    private static String mensajeError(Throwable causa) {
        if (causa == null || causa.getMessage() == null) return "Error desconocido";
        return causa.getMessage();
    }

    private void error(String mensaje) {
        JOptionPane.showMessageDialog(this, mensaje, "Error en la auditoría de actividades",
                JOptionPane.ERROR_MESSAGE);
    }

    //Solo el administrador puede auditar las actividades (D-016)
    public static boolean disponiblePara(Usuario usuario) {
        return usuario != null && usuario.rol() == Rol.ADMINISTRADOR;
    }

    /**
     * Inicia la pantalla. Argumentos opcionales: ROL URL.
     * Sin URL se usa el servicio simulado con datos de ejemplo.
     */
    public static void main(String[] args) {

        Rol rol = args.length > 0 ? Rol.valueOf(args[0]) : Rol.ADMINISTRADOR;
        Usuario administrador = new Usuario(System.getProperty("user.name"), rol);

        if (!disponiblePara(administrador)) {
            JOptionPane.showMessageDialog(null, "Solo el Administrador del Sistema puede auditar las actividades",
                    "Sin permiso", JOptionPane.ERROR_MESSAGE);
            return;
        }

        AuditoriaActividadesService servicio = args.length > 1
                ? new AuditoriaActividadesServiceHttp(args[1])
                : AuditoriaActividadesServiceSimulado.conDatosDeEjemplo();

        SwingUtilities.invokeLater(() -> new PantallaAuditoriaActividades(servicio, administrador).setVisible(true));
    }
}
