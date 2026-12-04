package solicitud;

import java.awt.BorderLayout;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.ExecutionException;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;

import paciente.Usuario;

/**
 * CU10: Ver revisiones periódicas (solo lectura, D-060).
 */

public class PantallaRevisionesPeriodicas extends JPanel {

    private static final DateTimeFormatter FORMATO_FECHA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private final DefaultTableModel modelo = new DefaultTableModel(
            new Object[] {"Tipo de prueba", "Revision", "Fecha", "Estado"}, 0) {

        @Override
        public boolean isCellEditable(int fila, int columna) {
            return false;
        }
    };

    private final JTable tabla = new JTable(modelo);
    private final JLabel mensaje = new JLabel();

    public PantallaRevisionesPeriodicas(
            SeguimientosService servicio,
            Usuario usuario) {

        this(servicio, usuario, false);
    }

    public PantallaRevisionesPeriodicas(
            SeguimientosService servicio,
            Usuario usuario,
            boolean asincrono) {

        if (servicio == null) {
            throw new IllegalArgumentException(
                    "El servicio es obligatorio");
        }

        setLayout(new BorderLayout(10, 10));
        add(new JLabel("Mis revisiones periodicas"), BorderLayout.NORTH);

        tabla.setName("tablaRevisiones");
        add(new JScrollPane(tabla), BorderLayout.CENTER);

        mensaje.setName("mensajeRevisiones");
        add(mensaje, BorderLayout.SOUTH);

        if (!PantallaPruebasSeguimiento.disponiblePara(usuario)) {
            tabla.setEnabled(false);
            mensaje.setText("Esta pantalla es solo para pacientes");
            return;
        }

        if (!asincrono) {
            try {
                mostrar(servicio.listarMisRevisiones(usuario));
            } catch (Exception e) {
                mostrarError();
            }
            return;
        }

        new SwingWorker<List<RevisionPeriodica>, Void>() {

            @Override
            protected List<RevisionPeriodica> doInBackground() throws Exception {
                return servicio.listarMisRevisiones(usuario);
            }

            @Override
            protected void done() {
                try {
                    mostrar(get());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    mostrarError();
                } catch (ExecutionException e) {
                    mostrarError();
                }
            }
        }.execute();
    }

    private void mostrar(List<RevisionPeriodica> revisiones) {

        modelo.setRowCount(0);

        for (RevisionPeriodica r : revisiones) {
            modelo.addRow(new Object[] {
                    r.tipoPruebaId(),
                    r.numero() + " de " + r.total(),
                    r.fechaPrevista() == null
                            ? ""
                            : r.fechaPrevista().format(FORMATO_FECHA),
                    estado(r.estado())});
        }

        mensaje.setText(revisiones.isEmpty()
                ? "No tienes revisiones periodicas"
                : "");
    }

    private void mostrarError() {

        mensaje.setText(
                "Error: no se pudieron cargar las revisiones periodicas");
    }

    static String estado(RevisionPeriodica.Estado estado) {

        return switch (estado) {
            case PENDIENTE_CITA -> "Pendiente de cita";
            case CITADA -> "Citada";
            case REALIZADA -> "Realizada";
            case PREVISTA -> "Prevista";
        };
    }
}
