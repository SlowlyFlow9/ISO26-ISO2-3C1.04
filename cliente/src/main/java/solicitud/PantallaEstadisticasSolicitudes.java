package solicitud;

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

import paciente.Rol;
import paciente.ServicioNoDisponibleException;
import paciente.SinPermisoException;
import paciente.Usuario;

/** CU21: consulta las estadísticas de solicitudes del médico (D-061). */
public class PantallaEstadisticasSolicitudes extends JPanel {

    private static final long serialVersionUID = 1L;

    private final EstadisticasSolicitudesService servicio;
    private final Usuario usuario;
    private final boolean asincrono;

    private final JTextField desde = new JTextField(10);
    private final JTextField hasta = new JTextField(10);
    private final JButton consultar =
            new JButton("Consultar estadísticas");
    private final JLabel totalSolicitudes = new JLabel("0");
    private final JLabel mensaje = new JLabel(" ");

    private final DefaultTableModel modeloEstado =
            modeloNoEditable("Estado", "Solicitudes");
    private final DefaultTableModel modeloTipo =
            modeloNoEditable("Tipo de prueba (ID)", "Solicitudes");
    private final DefaultTableModel modeloPrioridad =
            modeloNoEditable("Prioridad", "Solicitudes");

    private final JTable tablaEstado = new JTable(modeloEstado);
    private final JTable tablaTipo = new JTable(modeloTipo);
    private final JTable tablaPrioridad = new JTable(modeloPrioridad);

    public PantallaEstadisticasSolicitudes(
            EstadisticasSolicitudesService servicio,
            Usuario usuario) {
        this(servicio, usuario, false);
    }

    public PantallaEstadisticasSolicitudes(
            EstadisticasSolicitudesService servicio,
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

    private static DefaultTableModel modeloNoEditable(
            String columnaClave,
            String columnaCantidad) {
        return new DefaultTableModel(
                new Object[] {columnaClave, columnaCantidad}, 0) {
            private static final long serialVersionUID = 1L;

            @Override
            public boolean isCellEditable(int fila, int columna) {
                return false;
            }
        };
    }

    public static boolean disponiblePara(Usuario usuario) {
        return ValidadorEstadisticasSolicitudes.disponiblePara(usuario);
    }

    private void construir() {
        setLayout(new BorderLayout(10, 10));
        setBorder(new EmptyBorder(10, 10, 10, 10));
        mensaje.setName("mensaje");

        if (!disponiblePara(usuario)) {
            mostrarError(
                    "Solo un médico identificado puede consultar estadísticas");
            add(mensaje, BorderLayout.CENTER);
            return;
        }

        desde.setName("desde");
        hasta.setName("hasta");
        consultar.setName("consultar");
        totalSolicitudes.setName("totalSolicitudes");
        tablaEstado.setName("tablaEstado");
        tablaTipo.setName("tablaTipoPrueba");
        tablaPrioridad.setName("tablaPrioridad");

        consultar.addActionListener(evento -> consultarEstadisticas());

        JPanel formulario = new JPanel();
        formulario.add(new JLabel("Desde (AAAA-MM-DD, opcional)"));
        formulario.add(desde);
        formulario.add(new JLabel("Hasta (AAAA-MM-DD, opcional)"));
        formulario.add(hasta);
        formulario.add(consultar);

        JPanel cabecera = new JPanel(new BorderLayout());
        cabecera.add(new JLabel("Total de solicitudes:"), BorderLayout.WEST);
        cabecera.add(totalSolicitudes, BorderLayout.CENTER);
        cabecera.add(formulario, BorderLayout.SOUTH);
        add(cabecera, BorderLayout.NORTH);

        JPanel tablas = new JPanel(new GridLayout(1, 3, 8, 8));
        tablas.add(new JScrollPane(tablaEstado));
        tablas.add(new JScrollPane(tablaTipo));
        tablas.add(new JScrollPane(tablaPrioridad));
        add(tablas, BorderLayout.CENTER);
        add(mensaje, BorderLayout.SOUTH);

        mostrarMensaje(
                "Indica un periodo opcional y consulta tus estadísticas");
    }

    private void consultarEstadisticas() {
        limpiarResultados();

        final LocalDate fechaDesde;
        final LocalDate fechaHasta;
        try {
            fechaDesde = ValidadorEstadisticasSolicitudes.leerFechaOpcional(
                    desde.getText());
            fechaHasta = ValidadorEstadisticasSolicitudes.leerFechaOpcional(
                    hasta.getText());
            ValidadorEstadisticasSolicitudes.validarPeriodo(
                    fechaDesde, fechaHasta);
        } catch (IllegalArgumentException e) {
            mostrarError(e.getMessage());
            return;
        }

        cambiarFormularioHabilitado(false);
        mostrarMensaje("Consultando estadísticas...");

        if (asincrono) {
            consultarEnSegundoPlano(fechaDesde, fechaHasta);
            return;
        }

        try {
            mostrar(servicio.consultar(usuario, fechaDesde, fechaHasta));
        } catch (SinPermisoException
                | IllegalArgumentException
                | ServicioNoDisponibleException e) {
            mostrarError(e.getMessage());
        } finally {
            cambiarFormularioHabilitado(true);
        }
    }

    private void consultarEnSegundoPlano(
            LocalDate fechaDesde,
            LocalDate fechaHasta) {
        new SwingWorker<EstadisticasSolicitudes, Void>() {
            @Override
            protected EstadisticasSolicitudes doInBackground()
                    throws Exception {
                return servicio.consultar(
                        usuario, fechaDesde, fechaHasta);
            }

            @Override
            protected void done() {
                try {
                    mostrar(get());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    mostrarError("La consulta fue interrumpida");
                } catch (ExecutionException e) {
                    mostrarError(mensajeError(e.getCause()));
                } finally {
                    cambiarFormularioHabilitado(true);
                }
            }
        }.execute();
    }

    private static String mensajeError(Throwable error) {
        if (error == null || error.getMessage() == null
                || error.getMessage().isBlank()) {
            return "No se pudieron consultar las estadísticas";
        }
        return error.getMessage();
    }

    private void mostrar(EstadisticasSolicitudes estadisticas) {
        if (estadisticas == null) {
            mostrarError("No se han recibido estadísticas");
            return;
        }

        totalSolicitudes.setText(
                Long.toString(estadisticas.totalSolicitudes()));
        for (EstadisticasSolicitudes.ConteoEstado conteo
                : estadisticas.porEstado()) {
            modeloEstado.addRow(new Object[] {
                estadoLegible(conteo.estado()), conteo.cantidad()
            });
        }
        for (EstadisticasSolicitudes.ConteoTipoPrueba conteo
                : estadisticas.porTipoPrueba()) {
            modeloTipo.addRow(new Object[] {
                conteo.tipoPruebaId(), conteo.cantidad()
            });
        }
        for (EstadisticasSolicitudes.ConteoPrioridad conteo
                : estadisticas.porPrioridad()) {
            modeloPrioridad.addRow(new Object[] {
                prioridadLegible(conteo.prioridad()), conteo.cantidad()
            });
        }

        if (estadisticas.totalSolicitudes() == 0) {
            mostrarMensaje(
                    "No existen solicitudes en el periodo seleccionado");
        } else {
            mostrarMensaje("Estadísticas consultadas correctamente");
        }
    }

    private void limpiarResultados() {
        modeloEstado.setRowCount(0);
        modeloTipo.setRowCount(0);
        modeloPrioridad.setRowCount(0);
        totalSolicitudes.setText("0");
    }

    private void cambiarFormularioHabilitado(boolean habilitado) {
        desde.setEnabled(habilitado);
        hasta.setEnabled(habilitado);
        consultar.setEnabled(habilitado);
    }

    private static String estadoLegible(EstadoSolicitud estado) {
        return switch (estado) {
            case PENDIENTE_CITACION -> "Pendiente de citación";
            case CITADA -> "Citada";
            case REALIZADA -> "Realizada";
            case ANULADA -> "Anulada";
        };
    }

    private static String prioridadLegible(Prioridad prioridad) {
        return switch (prioridad) {
            case URGENTE -> "Urgente";
            case PREFERENTE -> "Preferente";
            case ORDINARIA -> "Ordinaria";
        };
    }

    private void mostrarMensaje(String texto) {
        mensaje.setForeground(Color.BLACK);
        mensaje.setText(texto);
    }

    private void mostrarError(String texto) {
        mensaje.setForeground(Color.RED);
        mensaje.setText("Error: "
                + (texto == null || texto.isBlank()
                        ? "No se pudieron consultar las estadísticas"
                        : texto));
    }
}
