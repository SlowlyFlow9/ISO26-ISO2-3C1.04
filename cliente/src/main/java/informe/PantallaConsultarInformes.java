package informe;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import java.util.function.Supplier;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

import paciente.Rol;
import paciente.Usuario;

/**
 * CU16 - Pantalla para que el medico consulte los informes de un paciente: busqueda por id de
 * paciente, lista de informes del mas reciente al mas antiguo y lectura del informe completo (D-051).
 */
public class PantallaConsultarInformes extends JFrame {

    private final InformesService servicio;
    private final Usuario usuario;

    //Busqueda
    private final JTextField pacienteId = new JTextField(10);
    private final JButton buscar = new JButton("Buscar");

    //Lista de informes del paciente buscado
    private final ModeloTablaInformes modelo = new ModeloTablaInformes();
    private final JTable tabla = new JTable(modelo);

    //Acciones
    private final JButton verInforme = new JButton("Ver informe");
    private final JLabel estado = new JLabel("Escribe el id del paciente y pulsa Buscar");

    public PantallaConsultarInformes(InformesService servicio, Usuario usuario) {

        super("CU16 - Consultar informes de pacientes");

        if (!disponiblePara(usuario)) {
            throw new IllegalArgumentException("La pantalla solo esta disponible para el rol Médico");
        }
        if (servicio == null) {
            throw new IllegalArgumentException("El servicio de informes es obligatorio");
        }

        this.servicio = servicio;
        this.usuario = usuario;

        //Nombres para localizar los componentes en las pruebas de la interfaz
        pacienteId.setName("pacienteId");
        buscar.setName("buscar");
        tabla.setName("tablaInformes");
        verInforme.setName("verInforme");
        estado.setName("estado");

        // ---- Busqueda ----
        JPanel busqueda = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        busqueda.setBorder(BorderFactory.createTitledBorder("Paciente"));
        busqueda.add(new JLabel("Id del paciente"));
        busqueda.add(pacienteId);
        busqueda.add(buscar);
        buscar.addActionListener(e -> buscarInformes());
        pacienteId.addActionListener(e -> buscarInformes());

        // ---- Lista ----
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabla.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) actualizarBotones();
        });

        JPanel listado = new JPanel(new BorderLayout());
        listado.setBorder(BorderFactory.createTitledBorder("Informes del paciente"));
        listado.add(new JScrollPane(tabla), BorderLayout.CENTER);

        // ---- Acciones ----
        verInforme.addActionListener(e -> verSeleccionado());
        JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        botones.add(verInforme);

        JPanel inferior = new JPanel(new BorderLayout());
        inferior.setBorder(BorderFactory.createEmptyBorder(0, 10, 6, 10));
        inferior.add(estado, BorderLayout.CENTER);
        inferior.add(botones, BorderLayout.EAST);

        JPanel principal = new JPanel(new BorderLayout(8, 8));
        principal.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        principal.add(busqueda, BorderLayout.NORTH);
        principal.add(listado, BorderLayout.CENTER);
        principal.add(inferior, BorderLayout.SOUTH);
        add(principal);

        actualizarBotones();
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(760, 480);
        setLocationRelativeTo(null);
    }

    // ---- Buscar ----

    private void buscarInformes() {

        //La interfaz solo valida el formato del id (D-013)
        String texto = pacienteId.getText();
        List<String> errores = ValidadorConsultaInforme.validarPacienteId(texto);
        if (!errores.isEmpty()) {
            error(String.join("\n", errores));
            return;
        }
        long id = ValidadorConsultaInforme.pacienteId(texto);

        ejecutar("Buscando informes...", () -> servicio.listarPorPaciente(usuario, id), lista -> {
            modelo.setInformes(lista);
            tabla.clearSelection();
            actualizarBotones();
            estado.setText(lista.isEmpty()
                    ? "El paciente " + id + " no tiene informes"
                    : lista.size() + " informe(s) del paciente " + id);
        }, () -> {
            modelo.setInformes(List.of());
            actualizarBotones();
            estado.setText("No se han podido consultar los informes");
        });
    }

    private ResumenInforme seleccionado() {
        return modelo.getInforme(tabla.getSelectedRow());
    }

    //El boton de ver informe solo se activa con un informe seleccionado
    private void actualizarBotones() {
        verInforme.setEnabled(seleccionado() != null);
    }

    // ---- Ver informe ----

    private void verSeleccionado() {
        ResumenInforme resumen = seleccionado();
        if (resumen == null) return;

        ejecutar("Abriendo el informe...", () -> servicio.consultar(usuario, resumen.id()), informe -> {
            JTextArea texto = new JTextArea(ModeloTablaInformes.textoInforme(informe), 16, 50);
            texto.setName("textoInforme");
            texto.setEditable(false);
            texto.setLineWrap(true);
            texto.setWrapStyleWord(true);
            texto.setCaretPosition(0);
            JOptionPane.showMessageDialog(this, new JScrollPane(texto),
                    "Informe " + informe.id(), JOptionPane.INFORMATION_MESSAGE);
            estado.setText("Informe " + informe.id() + " consultado");
        }, () -> estado.setText("No se ha podido abrir el informe"));
    }

    // ---- Utilidades ----

    //Ejecuta una llamada al servicio sin bloquear la ventana y trata el resultado o el error
    private <T> void ejecutar(String mensaje, Supplier<T> llamada, Consumer<T> alTerminar, Runnable siFalla) {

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
                    siFalla.run();
                } catch (ExecutionException ex) {
                    siFalla.run();
                    error(mensajeError(ex.getCause()));
                }
            }
        }.execute();
    }

    private void setControlesActivos(boolean activos) {
        buscar.setEnabled(activos);
        pacienteId.setEnabled(activos);
        tabla.setEnabled(activos);
        if (activos) {
            actualizarBotones();
        } else {
            verInforme.setEnabled(false);
        }
    }

    private static String mensajeError(Throwable causa) {
        if (causa == null || causa.getMessage() == null) return "Error desconocido";
        return causa.getMessage();
    }

    private void error(String mensaje) {
        JOptionPane.showMessageDialog(this, mensaje, "Error al consultar informes", JOptionPane.ERROR_MESSAGE);
    }

    //Solo el medico puede consultar informes (D-016)
    public static boolean disponiblePara(Usuario usuario) {
        return usuario != null && usuario.rol() == Rol.MEDICO;
    }

    /**
     * Inicia la pantalla. Argumentos opcionales: ROL URL.
     * Sin URL se usa el servicio simulado con datos de ejemplo (pacientes 101, 102 y 105).
     */
    public static void main(String[] args) {

        Rol rol = args.length > 0 ? Rol.valueOf(args[0]) : Rol.MEDICO;
        Usuario usuario = new Usuario(System.getProperty("user.name"), rol);

        if (!disponiblePara(usuario)) {
            JOptionPane.showMessageDialog(null, "Solo el médico puede consultar informes",
                    "Sin permiso", JOptionPane.ERROR_MESSAGE);
            return;
        }

        InformesService servicio = args.length > 1
                ? new InformesServiceHttp(args[1])
                : InformesServiceSimulado.conDatosDeEjemplo();

        SwingUtilities.invokeLater(() -> new PantallaConsultarInformes(servicio, usuario).setVisible(true));
    }
}
