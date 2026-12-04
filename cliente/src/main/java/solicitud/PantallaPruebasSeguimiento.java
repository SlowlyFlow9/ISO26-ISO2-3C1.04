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

import paciente.Rol;
import paciente.Usuario;

/**
 * CU09: Ver pruebas de seguimiento (solo lectura).
 */

public class PantallaPruebasSeguimiento extends JPanel {

    private static final DateTimeFormatter FORMATO_FECHA =
            DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final SeguimientosService servicio;
    private final Usuario usuario;

    private final DefaultTableModel modelo = new DefaultTableModel(
            new Object[] {"Tipo de prueba", "Prescrita el",
                    "Periodicidad", "Repeticiones", "Estado"}, 0) {

        @Override
        public boolean isCellEditable(int fila, int columna) {
            return false;
        }
    };

    private final JTable tabla = new JTable(modelo);
    private final JLabel mensaje = new JLabel();

    public PantallaPruebasSeguimiento(
            SeguimientosService servicio,
            Usuario usuario) {

        this(servicio, usuario, false);
    }

    public PantallaPruebasSeguimiento(
            SeguimientosService servicio,
            Usuario usuario,
            boolean asincrono) {

        if (servicio == null) {
            throw new IllegalArgumentException(
                    "El servicio es obligatorio");
        }

        this.servicio = servicio;
        this.usuario = usuario;

        setLayout(new BorderLayout(10, 10));
        add(new JLabel("Mis pruebas de seguimiento"), BorderLayout.NORTH);

        tabla.setName("tablaSeguimientos");
        add(new JScrollPane(tabla), BorderLayout.CENTER);

        mensaje.setName("mensajeSeguimientos");
        add(mensaje, BorderLayout.SOUTH);

        if (!disponiblePara(usuario)) {
            tabla.setEnabled(false);
            mensaje.setText("Esta pantalla es solo para pacientes");
            return;
        }

        if (!asincrono) {
            try {
                mostrar(servicio.listarMisSeguimientos(usuario));
            } catch (Exception e) {
                mostrarError();
            }
            return;
        }

        new SwingWorker<List<SolicitudPrueba>, Void>() {

            @Override
            protected List<SolicitudPrueba> doInBackground() throws Exception {
                return servicio.listarMisSeguimientos(usuario);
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

    public static boolean disponiblePara(Usuario usuario) {

        return usuario != null && usuario.rol() == Rol.PACIENTE;
    }

    private void mostrar(List<SolicitudPrueba> seguimientos) {

        modelo.setRowCount(0);

        for (SolicitudPrueba s : seguimientos) {
            modelo.addRow(new Object[] {
                    s.getTipoPruebaId(),
                    s.getFechaSolicitud() == null
                            ? ""
                            : s.getFechaSolicitud().format(FORMATO_FECHA),
                    periodicidad(s.getIntervalo(), s.getUnidad()),
                    s.getNumeroRepeticiones(),
                    estado(s.getEstado())});
        }

        mensaje.setText(seguimientos.isEmpty()
                ? "No tienes pruebas de seguimiento"
                : "");
    }

    private void mostrarError() {

        mensaje.setText(
                "Error: no se pudieron cargar las pruebas de seguimiento");
    }

    /** «cada mes», «cada 3 meses», «cada 2 semanas»... */
    static String periodicidad(int intervalo, UnidadPeriodicidad unidad) {

        String[] nombres = switch (unidad) {
            case DIAS -> new String[] {"día", "días"};
            case SEMANAS -> new String[] {"semana", "semanas"};
            case MESES -> new String[] {"mes", "meses"};
        };

        return intervalo == 1
                ? "cada " + nombres[0]
                : "cada " + intervalo + " " + nombres[1];
    }

    static String estado(EstadoSolicitud estado) {

        return switch (estado) {
            case PENDIENTE_CITACION -> "Pendiente de cita";
            case CITADA -> "Citada";
            case REALIZADA -> "Realizada";
            case ANULADA -> "Anulada";
        };
    }
}
