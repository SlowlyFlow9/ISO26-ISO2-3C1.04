package auditoria;

import java.awt.BorderLayout;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.ExecutionException;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;

import paciente.Rol;
import paciente.Usuario;

/** CU41: consulta de los accesos a datos clínicos por el administrador. */
public class PantallaAuditoriaAccesos extends JPanel {

    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter FORMATO =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    private final AuditoriaAccesosService servicio;
    private final Usuario usuario;
    private final boolean asincrono;

    private final DefaultTableModel modelo =
            new DefaultTableModel(
                    new Object[] {
                            "Fecha y hora", "Usuario", "Rol",
                            "Operación", "Recurso", "ID recurso",
                            "Resultado"
                    }, 0) {
                private static final long serialVersionUID = 1L;

                @Override
                public boolean isCellEditable(int fila, int columna) {
                    return false;
                }
            };

    private final JTable tabla = new JTable(modelo);
    private final JLabel mensaje = new JLabel(" ");
    private final JButton actualizar =
            new JButton("Actualizar");

    public PantallaAuditoriaAccesos(
            AuditoriaAccesosService servicio,
            Usuario usuario) {
        this(servicio, usuario, true);
    }

    PantallaAuditoriaAccesos(
            AuditoriaAccesosService servicio,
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
        actualizar();
    }

    public static boolean disponiblePara(Usuario usuario) {
        return usuario != null
                && usuario.rol() == Rol.ADMINISTRADOR;
    }

    private void construir() {
        setLayout(new BorderLayout(8, 8));

        JLabel titulo = new JLabel("Auditoría de accesos clínicos");
        add(titulo, BorderLayout.NORTH);

        tabla.setName("tablaAuditoria");
        tabla.setFillsViewportHeight(true);
        add(new JScrollPane(tabla), BorderLayout.CENTER);

        JPanel inferior = new JPanel(new BorderLayout(8, 0));
        mensaje.setName("mensajeAuditoria");
        inferior.add(mensaje, BorderLayout.CENTER);

        actualizar.setName("botonActualizarAuditoria");
        actualizar.addActionListener(evento -> actualizar());
        inferior.add(actualizar, BorderLayout.EAST);
        add(inferior, BorderLayout.SOUTH);
    }

    public void actualizar() {
        if (!disponiblePara(usuario)) {
            presentarError(
                    "Solo el administrador puede consultar la auditoría");
            actualizar.setEnabled(false);
            return;
        }

        actualizar.setEnabled(false);
        mensaje.setText("Cargando registros de auditoría...");

        if (asincrono) {
            new SwingWorker<List<AccesoClinico>, Void>() {
                @Override
                protected List<AccesoClinico> doInBackground()
                        throws Exception {
                    return servicio.listarAccesos(usuario);
                }

                @Override
                protected void done() {
                    try {
                        presentar(get());
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        presentarError(
                                "La consulta de auditoría fue interrumpida");
                    } catch (ExecutionException e) {
                        Throwable causa = e.getCause();
                        presentarError(causa == null
                                ? null : causa.getMessage());
                    } catch (RuntimeException e) {
                        presentarError(e.getMessage());
                    } finally {
                        actualizar.setEnabled(true);
                    }
                }
            }.execute();
            return;
        }

        try {
            presentar(servicio.listarAccesos(usuario));
        } catch (Exception e) {
            presentarError(e.getMessage());
        } finally {
            actualizar.setEnabled(true);
        }
    }

    private void presentar(List<AccesoClinico> accesos) {
        if (accesos == null
                || accesos.stream().anyMatch(acceso -> acceso == null)) {
            throw new IllegalArgumentException(
                    "El listado de auditoría no es válido");
        }

        modelo.setRowCount(0);
        for (AccesoClinico acceso : accesos) {
            modelo.addRow(new Object[] {
                    formatear(acceso.fechaHora()),
                    acceso.usuario(),
                    acceso.rol(),
                    acceso.operacion(),
                    acceso.recurso(),
                    acceso.recursoId() == null
                            ? "" : acceso.recursoId(),
                    acceso.resultado()
            });
        }

        mensaje.setText(accesos.isEmpty()
                ? "No hay accesos clínicos registrados"
                : accesos.size() + " acceso(s) registrado(s)");
    }

    private void presentarError(String texto) {
        modelo.setRowCount(0);
        mensaje.setText("Error: " + (texto == null
                ? "No se pudo consultar la auditoría" : texto));
    }

    private static String formatear(LocalDateTime fechaHora) {
        return fechaHora == null ? "" : fechaHora.format(FORMATO);
    }
}
