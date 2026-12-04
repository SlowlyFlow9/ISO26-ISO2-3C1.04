package reporte;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.GridLayout;
import java.time.LocalDate;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

import paciente.Rol;
import paciente.Usuario;

/** CU44: pantalla para generar reportes de uso. */
public class PantallaReportesUso extends JPanel {

    private static final long serialVersionUID = 1L;

    private final ReportesUsoService servicio;
    private final Usuario usuario;

    private final JTextField desde = new JTextField(12);
    private final JTextField hasta = new JTextField(12);

    private final JButton generar =
            new JButton("Generar reporte");

    private final JLabel solicitudes = new JLabel("0");
    private final JLabel anulaciones = new JLabel("0");
    private final JLabel informes = new JLabel("0");

    private final JLabel mensaje = new JLabel(" ");

    private final DefaultTableModel modelo =
            new DefaultTableModel(
                    new Object[]{
                        "Fecha",
                        "Solicitudes",
                        "Anulaciones",
                        "Informes"
                    }, 0) {

        private static final long serialVersionUID = 1L;

        @Override
        public boolean isCellEditable(
                int fila, int columna) {

            return false;
        }
    };

    private final JTable tabla = new JTable(modelo);

    public PantallaReportesUso(
            ReportesUsoService servicio,
            Usuario usuario) {

        if (servicio == null) {

            throw new IllegalArgumentException(
                    "El servicio es obligatorio");
        }

        this.servicio = servicio;
        this.usuario = usuario;

        construir();
    }

    public static boolean disponiblePara(Usuario usuario) {

        return usuario != null
                && usuario.rol() == Rol.ADMINISTRADOR;
    }

    private void construir() {

        setLayout(new BorderLayout(10, 10));

        setBorder(new EmptyBorder(10, 10, 10, 10));

        mensaje.setName("mensaje");

        if (!disponiblePara(usuario)) {

            mostrarError(
                    "Solo el administrador puede generar reportes");

            add(mensaje, BorderLayout.CENTER);

            return;
        }

        desde.setName("desde");
        hasta.setName("hasta");

        LocalDate hoy = LocalDate.now();

        desde.setText(
                hoy.withDayOfMonth(1).toString());

        hasta.setText(hoy.toString());

        generar.setName("generar");

        generar.addActionListener(
                evento -> generarReporte());

        JPanel formulario = new JPanel();

        formulario.add(new JLabel("Desde (AAAA-MM-DD)"));
        formulario.add(desde);

        formulario.add(new JLabel("Hasta (AAAA-MM-DD)"));
        formulario.add(hasta);

        formulario.add(generar);

        solicitudes.setName("solicitudes");
        anulaciones.setName("anulaciones");
        informes.setName("informes");

        JPanel resumen = new JPanel(
                new GridLayout(2, 3, 8, 8));

        resumen.setBorder(
                new EmptyBorder(10, 10, 10, 10));

        resumen.add(new JLabel("Solicitudes registradas"));
        resumen.add(new JLabel("Solicitudes anuladas"));
        resumen.add(new JLabel("Informes creados"));

        resumen.add(solicitudes);
        resumen.add(anulaciones);
        resumen.add(informes);

        JPanel cabecera = new JPanel(
                new BorderLayout());

        cabecera.add(formulario, BorderLayout.NORTH);
        cabecera.add(resumen, BorderLayout.CENTER);

        add(cabecera, BorderLayout.NORTH);

        tabla.setName("tabla");

        tabla.setFillsViewportHeight(true);

        add(new JScrollPane(tabla), BorderLayout.CENTER);

        add(mensaje, BorderLayout.SOUTH);

        mostrarMensaje(
                "Selecciona un periodo y genera el reporte");
    }

    private void generarReporte() {

        limpiarResultados();

        try {

            LocalDate fechaDesde =
                    ValidadorReporteUso.leerFecha(
                            desde.getText());

            LocalDate fechaHasta =
                    ValidadorReporteUso.leerFecha(
                            hasta.getText());

            ValidadorReporteUso.validarPeriodo(
                    fechaDesde, fechaHasta);

            ReporteUso reporte = servicio.generar(
                    usuario, fechaDesde, fechaHasta);

            if (reporte == null) {

                throw new IllegalArgumentException(
                        "No se ha recibido ningún reporte");
            }

            mostrarReporte(reporte);

        } catch (Exception e) {

            mostrarError(e.getMessage());
        }
    }

    private void mostrarReporte(ReporteUso reporte) {

        solicitudes.setText(
                Long.toString(reporte.solicitudes()));

        anulaciones.setText(
                Long.toString(reporte.anulaciones()));

        informes.setText(
                Long.toString(reporte.informes()));

        for (ActividadDiaria dia : reporte.detalle()) {

            modelo.addRow(new Object[]{
                dia.fecha(),
                dia.solicitudes(),
                dia.anulaciones(),
                dia.informes()
            });
        }

        if (reporte.detalle().isEmpty()) {

            mostrarMensaje(
                    "No existe actividad en el periodo seleccionado");

        } else {

            mostrarMensaje(
                    "Reporte generado correctamente");
        }
    }

    private void limpiarResultados() {

        modelo.setRowCount(0);

        solicitudes.setText("0");
        anulaciones.setText("0");
        informes.setText("0");
    }

    private void mostrarMensaje(String texto) {

        mensaje.setForeground(Color.BLACK);

        mensaje.setText(texto);
    }

    private void mostrarError(String texto) {

        mensaje.setForeground(Color.RED);

        mensaje.setText("Error: "
                + (texto == null
                        ? "No se pudo generar el reporte"
                        : texto));
    }
}