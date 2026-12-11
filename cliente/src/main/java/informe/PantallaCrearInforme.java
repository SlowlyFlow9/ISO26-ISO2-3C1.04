package informe;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.GridLayout;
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
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import paciente.Rol;
import paciente.Usuario;

/**
 * CU15 - Pantalla para que el medico cree el informe de una prueba realizada:
 * listado de pruebas pendientes de informe y formulario con hallazgos, conclusion
 * y recomendaciones (D-049 y D-050).
 */
public class PantallaCrearInforme extends JFrame {

    private final InformesService servicio;
    private final Usuario usuario;

    //Listado de pruebas pendientes de informe
    private final ModeloTablaPendientesInforme modelo = new ModeloTablaPendientesInforme();
    private final JTable tabla = new JTable(modelo);
    private final JButton actualizar = new JButton("Actualizar");

    //Formulario del informe
    private final JLabel pruebaSeleccionada = new JLabel("Selecciona una prueba de la tabla");
    private final JTextArea hallazgos = areaTexto();
    private final JTextArea conclusion = areaTexto();
    private final JTextArea recomendaciones = areaTexto();
    private final JLabel contadorHallazgos = new JLabel();
    private final JLabel contadorConclusion = new JLabel();
    private final JLabel contadorRecomendaciones = new JLabel();

    //Acciones
    private final JButton guardar = new JButton("Guardar informe");
    private final JLabel estado = new JLabel(" ");

    public PantallaCrearInforme(InformesService servicio, Usuario usuario) {

        super("CU15 - Crear informe de paciente");

        if (!disponiblePara(usuario)) {
            throw new IllegalArgumentException("La pantalla solo esta disponible para el rol Médico");
        }
        if (servicio == null) {
            throw new IllegalArgumentException("El servicio de informes es obligatorio");
        }

        this.servicio = servicio;
        this.usuario = usuario;

        //Nombres para localizar los componentes en las pruebas de la interfaz
        tabla.setName("tablaPendientes");
        actualizar.setName("actualizar");
        hallazgos.setName("hallazgos");
        conclusion.setName("conclusion");
        recomendaciones.setName("recomendaciones");
        guardar.setName("guardar");
        estado.setName("estado");
        pruebaSeleccionada.setName("pruebaSeleccionada");

        // ---- Parte superior: pruebas pendientes de informe ----
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabla.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) alCambiarSeleccion();
        });
        actualizar.addActionListener(e -> cargarPendientes());

        JPanel barraListado = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        barraListado.add(actualizar);

        JPanel listado = new JPanel(new BorderLayout(4, 4));
        listado.setBorder(BorderFactory.createTitledBorder("Pruebas realizadas pendientes de informe"));
        listado.add(new JScrollPane(tabla), BorderLayout.CENTER);
        listado.add(barraListado, BorderLayout.SOUTH);

        // ---- Parte inferior: formulario del informe ----
        JPanel campos = new JPanel(new GridLayout(3, 1, 6, 6));
        campos.add(campo("Hallazgos *", hallazgos, contadorHallazgos));
        campos.add(campo("Conclusión *", conclusion, contadorConclusion));
        campos.add(campo("Recomendaciones (opcional)", recomendaciones, contadorRecomendaciones));

        JPanel formulario = new JPanel(new BorderLayout(4, 4));
        formulario.setBorder(BorderFactory.createTitledBorder("Informe"));
        formulario.add(pruebaSeleccionada, BorderLayout.NORTH);
        formulario.add(campos, BorderLayout.CENTER);

        JSplitPane division = new JSplitPane(JSplitPane.VERTICAL_SPLIT, listado, formulario);
        division.setResizeWeight(0.4);

        guardar.addActionListener(e -> guardarInforme());
        JPanel botones = new JPanel(new FlowLayout(FlowLayout.RIGHT));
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

        //Contadores de caracteres de cada texto
        vincularContador(hallazgos, contadorHallazgos);
        vincularContador(conclusion, contadorConclusion);
        vincularContador(recomendaciones, contadorRecomendaciones);

        actualizarControles();
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setSize(820, 680);
        setLocationRelativeTo(null);

        //Al abrir se cargan las pruebas pendientes de informe
        cargarPendientes();
    }

    // ---- Carga ----

    private void cargarPendientes() {
        ejecutar("Buscando pruebas pendientes de informe...", () -> servicio.consultarPendientes(usuario),
                lista -> {
                    modelo.setSolicitudes(lista);
                    tabla.clearSelection();
                    alCambiarSeleccion();
                    estado.setText(lista.isEmpty()
                            ? "No hay pruebas realizadas pendientes de informe"
                            : lista.size() + " prueba(s) pendiente(s) de informe");
                }, "No se han podido cargar las pruebas pendientes de informe");
    }

    private SolicitudPendienteInforme seleccionada() {
        return modelo.getSolicitud(tabla.getSelectedRow());
    }

    private void alCambiarSeleccion() {
        SolicitudPendienteInforme s = seleccionada();
        pruebaSeleccionada.setText(s == null
                ? "Selecciona una prueba de la tabla"
                : "Informe de la solicitud " + s.solicitudId() + " · paciente " + s.pacienteId()
                        + " · tipo de prueba ID " + s.tipoPruebaId());
        actualizarControles();
    }

    //El formulario y el boton de guardar solo se activan con una prueba seleccionada
    private void actualizarControles() {
        boolean haySeleccion = seleccionada() != null;
        guardar.setEnabled(haySeleccion);
        hallazgos.setEnabled(haySeleccion);
        conclusion.setEnabled(haySeleccion);
        recomendaciones.setEnabled(haySeleccion);
    }

    // ---- Guardar ----

    private void guardarInforme() {

        SolicitudPendienteInforme prueba = seleccionada();
        if (prueba == null) {
            error("Selecciona la prueba que vas a informar");
            return;
        }

        DatosCreacionInforme datos = new DatosCreacionInforme(prueba.solicitudId(),
                hallazgos.getText().trim(), conclusion.getText().trim(),
                recomendaciones.getText().isBlank() ? null : recomendaciones.getText().trim());

        //La interfaz solo valida el formato (D-013)
        List<String> errores = ValidadorInforme.validar(datos);
        if (!errores.isEmpty()) {
            error(String.join("\n", errores));
            return;
        }

        ejecutar("Guardando el informe...", () -> servicio.crear(usuario, datos), informe -> {
            confirmar("Informe " + informe.id() + " de la solicitud " + informe.solicitudId()
                    + " guardado correctamente.");
            limpiarFormulario();
            cargarPendientes();
        }, "No se ha guardado el informe");
    }

    private void limpiarFormulario() {
        hallazgos.setText("");
        conclusion.setText("");
        recomendaciones.setText("");
    }

    // ---- Utilidades ----

    //Ejecuta una llamada al servicio sin bloquear la ventana y trata el resultado o el error
    private <T> void ejecutar(String mensaje, Supplier<T> llamada, Consumer<T> alTerminar,
            String mensajeFallo) {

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
        }
    }

    private static String mensajeError(Throwable causa) {
        if (causa == null || causa.getMessage() == null) return "Error desconocido";
        return causa.getMessage();
    }

    private void confirmar(String mensaje) {
        JOptionPane.showMessageDialog(this, mensaje, "Crear informe", JOptionPane.INFORMATION_MESSAGE);
    }

    private void error(String mensaje) {
        JOptionPane.showMessageDialog(this, mensaje, "Error al crear el informe", JOptionPane.ERROR_MESSAGE);
    }

    private static JTextArea areaTexto() {
        JTextArea area = new JTextArea(4, 40);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        return area;
    }

    //Etiqueta, area de texto con barra de desplazamiento y contador de caracteres
    private static JPanel campo(String titulo, JTextArea area, JLabel contador) {
        JPanel cabecera = new JPanel(new BorderLayout());
        cabecera.add(new JLabel(titulo), BorderLayout.WEST);
        cabecera.add(contador, BorderLayout.EAST);

        JPanel panel = new JPanel(new BorderLayout(2, 2));
        panel.add(cabecera, BorderLayout.NORTH);
        panel.add(new JScrollPane(area), BorderLayout.CENTER);
        return panel;
    }

    //Muestra cuantos caracteres se han escrito sobre el maximo de D-049
    private static void vincularContador(JTextArea area, JLabel contador) {
        Runnable refrescar = () -> {
            int usados = area.getText().trim().length();
            contador.setText(usados + " / " + ValidadorInforme.MAXIMO_CARACTERES);
            contador.setForeground(usados > ValidadorInforme.MAXIMO_CARACTERES
                    ? Color.RED : UIManager.getColor("Label.foreground"));
        };
        area.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                refrescar.run();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                refrescar.run();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                refrescar.run();
            }
        });
        refrescar.run();
    }

    //Solo el medico puede crear informes (D-016)
    public static boolean disponiblePara(Usuario usuario) {
        return usuario != null && usuario.rol() == Rol.MEDICO;
    }

    /**
     * Inicia la pantalla. Argumentos opcionales: ROL URL.
     * Sin URL se usa el servicio simulado con datos de ejemplo.
     */
    public static void main(String[] args) {

        Rol rol = args.length > 0 ? Rol.valueOf(args[0]) : Rol.MEDICO;
        Usuario usuario = new Usuario(System.getProperty("user.name"), rol);

        if (!disponiblePara(usuario)) {
            JOptionPane.showMessageDialog(null, "Solo el médico puede crear informes",
                    "Sin permiso", JOptionPane.ERROR_MESSAGE);
            return;
        }

        InformesService servicio = args.length > 1
                ? new InformesServiceHttp(args[1])
                : InformesServiceSimulado.conDatosDeEjemplo();

        SwingUtilities.invokeLater(() -> new PantallaCrearInforme(servicio, usuario).setVisible(true));
    }
}
