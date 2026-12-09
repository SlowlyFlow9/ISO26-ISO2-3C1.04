package reporte;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.util.concurrent.ExecutionException;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;

import paciente.ServicioNoDisponibleException;
import paciente.SinPermisoException;
import paciente.Usuario;

/** Pantalla de informes de cancelaciones de citas (CU32). */
public class PantallaCancelaciones extends JPanel {

    private static final long serialVersionUID = 1L;

    private final CancelacionesService servicio;
    private final Usuario usuario;
    private final boolean asincrono;

    private final JTextField desde = new JTextField(10);
    private final JTextField hasta = new JTextField(10);

    private final JButton generar =
            new JButton("Generar informe");

    private final JLabel total =
            new JLabel("Total de cancelaciones: 0");

    private final JLabel mensaje = new JLabel(" ");

    private final DefaultTableModel modelo =
            new DefaultTableModel(
                    new Object[] {
                        "Fecha", "Cancelaciones"
                    }, 0) {

                private static final long serialVersionUID = 1L;

                @Override
                public boolean isCellEditable(
                        int fila, int columna) {

                    return false;
                }
            };

    private final JTable tabla = new JTable(modelo);

    public PantallaCancelaciones(
            CancelacionesService servicio,
            Usuario usuario) {

        this(servicio, usuario, true);
    }

    public PantallaCancelaciones(
            CancelacionesService servicio,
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
    }

    public static boolean disponiblePara(Usuario usuario) {

        return ValidadorCancelaciones.disponiblePara(usuario);
    }

    private void construir() {

        setName("pantallaCancelaciones");

        setLayout(new BorderLayout(10, 10));
        setBorder(new EmptyBorder(10, 10, 10, 10));

        mensaje.setName("mensaje");

        if (!disponiblePara(usuario)) {

            mostrarError(
                    "Solo Personal Administrativo puede generar el informe");

            add(mensaje, BorderLayout.CENTER);
            return;
        }

        LocalDate hoy = LocalDate.now();

        desde.setText(hoy.withDayOfMonth(1).toString());
        hasta.setText(hoy.toString());

        desde.setName("desde");
        hasta.setName("hasta");
        generar.setName("generar");
        total.setName("totalCancelaciones");
        tabla.setName("tablaCancelaciones");

        tabla.setFillsViewportHeight(true);

        generar.addActionListener(
                evento -> generarInforme());

        JPanel formulario =
                new JPanel(new GridLayout(1, 5, 6, 4));

        formulario.add(new JLabel("Desde (AAAA-MM-DD)"));
        formulario.add(desde);
        formulario.add(new JLabel("Hasta (AAAA-MM-DD)"));
        formulario.add(hasta);
        formulario.add(generar);

        JPanel resultados =
                new JPanel(new BorderLayout(5, 5));

        resultados.add(total, BorderLayout.NORTH);
        resultados.add(
                new JScrollPane(tabla), BorderLayout.CENTER);

        add(formulario, BorderLayout.NORTH);
        add(resultados, BorderLayout.CENTER);
        add(mensaje, BorderLayout.SOUTH);

        mostrarMensaje(
                "Selecciona un periodo para generar el informe");
    }

    private void generarInforme() {

        limpiarResultados();

        final LocalDate fechaDesde;
        final LocalDate fechaHasta;

        try {

            fechaDesde = ValidadorCancelaciones.leerFecha(
                    desde.getText());

            fechaHasta = ValidadorCancelaciones.leerFecha(
                    hasta.getText());

            ValidadorCancelaciones.validarPeriodo(
                    fechaDesde, fechaHasta);

        } catch (IllegalArgumentException e) {

            mostrarError(e.getMessage());
            return;
        }

        cambiarFormularioHabilitado(false);

        mostrarMensaje("Generando informe...");

        if (asincrono) {

            generarEnSegundoPlano(
                    fechaDesde, fechaHasta);

            return;
        }

        try {

            mostrar(servicio.generar(
                    usuario, fechaDesde, fechaHasta));

        } catch (SinPermisoException
                | IllegalArgumentException
                | ServicioNoDisponibleException e) {

            mostrarError(e.getMessage());

        } finally {

            cambiarFormularioHabilitado(true);
        }
    }

    private void generarEnSegundoPlano(
            LocalDate fechaDesde,
            LocalDate fechaHasta) {

        new SwingWorker<InformeCancelaciones, Void>() {

            @Override
            protected InformeCancelaciones doInBackground()
                    throws Exception {

                return servicio.generar(
                        usuario, fechaDesde, fechaHasta);
            }

            @Override
            protected void done() {

                try {

                    mostrar(get());

                } catch (InterruptedException e) {

                    Thread.currentThread().interrupt();

                    mostrarError(
                            "La consulta fue interrumpida");

                } catch (ExecutionException e) {

                    Throwable causa = e.getCause();

                    mostrarError(causa == null
                            ? null : causa.getMessage());

                } finally {

                    cambiarFormularioHabilitado(true);
                }
            }

        }.execute();
    }

    private void mostrar(InformeCancelaciones informe) {

        if (informe == null) {

            mostrarError(
                    "No se ha recibido ningún informe");

            return;
        }

        total.setText(
                "Total de cancelaciones: "
                + informe.totalCancelaciones());

        for (InformeCancelaciones.CancelacionesDia dia
                : informe.detalle()) {

            modelo.addRow(new Object[] {

                dia.fecha(),
                dia.cancelaciones()
            });
        }

        if (informe.detalle().isEmpty()) {

            mostrarMensaje(
                    "No hay cancelaciones en el periodo seleccionado");

        } else {

            mostrarMensaje(
                    "Informe generado correctamente");
        }
    }

    private void limpiarResultados() {

        modelo.setRowCount(0);

        total.setText("Total de cancelaciones: 0");
    }

    private void cambiarFormularioHabilitado(
            boolean habilitado) {

        desde.setEnabled(habilitado);
        hasta.setEnabled(habilitado);
        generar.setEnabled(habilitado);
    }

    private void mostrarMensaje(String texto) {

        mensaje.setForeground(Color.BLACK);
        mensaje.setText(texto);
    }

    private void mostrarError(String texto) {

        mensaje.setForeground(Color.RED);

        mensaje.setText("Error: "
                + (texto == null || texto.isBlank()
                        ? "No se pudo generar el informe"
                        : texto));
    }
}