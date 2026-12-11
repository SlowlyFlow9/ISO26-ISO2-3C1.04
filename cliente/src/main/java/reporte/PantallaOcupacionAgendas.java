package reporte;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.util.Locale;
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

/** CU30: pantalla de informes de ocupación de agendas (D-062). */
public class PantallaOcupacionAgendas extends JPanel {

    private static final long serialVersionUID = 1L;

    private final OcupacionAgendasService servicio;
    private final Usuario usuario;
    private final boolean asincrono;

    private final JTextField desde = new JTextField(10);
    private final JTextField hasta = new JTextField(10);
    private final JTextField medicoId = new JTextField(5);
    private final JTextField agendaId = new JTextField(5);
    private final JButton consultar =
            new JButton("Consultar informe");
    private final JLabel mensaje = new JLabel(" ");

    private final DefaultTableModel modelo =
            new DefaultTableModel(
                    new Object[] {
                        "Agenda", "Médico", "Fecha",
                        "Huecos ocupados", "Capacidad",
                        "Ocupación"
                    }, 0) {
                private static final long serialVersionUID = 1L;

                @Override
                public boolean isCellEditable(
                        int fila, int columna) {
                    return false;
                }
            };
    private final JTable tabla = new JTable(modelo);

    public PantallaOcupacionAgendas(
            OcupacionAgendasService servicio,
            Usuario usuario) {
        this(servicio, usuario, false);
    }

    public PantallaOcupacionAgendas(
            OcupacionAgendasService servicio,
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
        return usuario != null
                && usuario.nombre() != null
                && !usuario.nombre().isBlank()
                && usuario.rol() == Rol.PERSONAL_ADMINISTRATIVO;
    }

    private void construir() {
        setLayout(new BorderLayout(10, 10));
        setBorder(new EmptyBorder(10, 10, 10, 10));
        mensaje.setName("mensaje");

        if (!disponiblePara(usuario)) {
            mostrarError(
                    "Solo Personal Administrativo puede consultar el informe");
            add(mensaje, BorderLayout.CENTER);
            return;
        }

        LocalDate hoy = LocalDate.now();
        desde.setText(hoy.withDayOfMonth(1).toString());
        hasta.setText(hoy.toString());

        desde.setName("desde");
        hasta.setName("hasta");
        medicoId.setName("medicoId");
        agendaId.setName("agendaId");
        consultar.setName("consultar");
        tabla.setName("tablaAgendas");
        tabla.setFillsViewportHeight(true);

        consultar.addActionListener(evento -> consultarInforme());

        JPanel formulario = new JPanel(new GridLayout(2, 5, 6, 4));
        formulario.add(new JLabel("Desde (AAAA-MM-DD)"));
        formulario.add(desde);
        formulario.add(new JLabel("Hasta (AAAA-MM-DD)"));
        formulario.add(hasta);
        formulario.add(consultar);
        formulario.add(new JLabel("Médico (ID, opcional)"));
        formulario.add(medicoId);
        formulario.add(new JLabel("Agenda (ID, opcional)"));
        formulario.add(agendaId);
        formulario.add(new JLabel());

        add(formulario, BorderLayout.NORTH);
        add(new JScrollPane(tabla), BorderLayout.CENTER);
        add(mensaje, BorderLayout.SOUTH);
        mostrarMensaje(
                "Selecciona un periodo y, si quieres, filtra por médico o agenda");
    }

    private void consultarInforme() {
        limpiarResultados();

        final LocalDate fechaDesde;
        final LocalDate fechaHasta;
        final Long filtroMedico;
        final Long filtroAgenda;
        try {
            fechaDesde = ValidadorOcupacionAgendas.leerFecha(
                    desde.getText());
            fechaHasta = ValidadorOcupacionAgendas.leerFecha(
                    hasta.getText());
            ValidadorOcupacionAgendas.validarPeriodo(
                    fechaDesde, fechaHasta);
            filtroMedico = ValidadorOcupacionAgendas.leerIdOpcional(
                    medicoId.getText());
            filtroAgenda = ValidadorOcupacionAgendas.leerIdOpcional(
                    agendaId.getText());
        } catch (IllegalArgumentException e) {
            mostrarError(e.getMessage());
            return;
        }

        cambiarFormularioHabilitado(false);
        mostrarMensaje("Consultando informe...");
        if (asincrono) {
            consultarEnSegundoPlano(
                    fechaDesde, fechaHasta, filtroMedico, filtroAgenda);
            return;
        }

        try {
            mostrar(servicio.consultar(
                    usuario, fechaDesde, fechaHasta,
                    filtroMedico, filtroAgenda));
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
            LocalDate fechaHasta,
            Long filtroMedico,
            Long filtroAgenda) {
        new SwingWorker<InformeOcupacionAgendas, Void>() {
            @Override
            protected InformeOcupacionAgendas doInBackground()
                    throws Exception {
                return servicio.consultar(
                        usuario, fechaDesde, fechaHasta,
                        filtroMedico, filtroAgenda);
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

    private void mostrar(InformeOcupacionAgendas informe) {
        if (informe == null) {
            mostrarError("No se ha recibido ningún informe");
            return;
        }
        for (InformeOcupacionAgendas.OcupacionAgenda fila
                : informe.agendas()) {
            String porcentaje = fila.porcentajeOcupacion() == null
                    ? "Sin capacidad"
                    : String.format(
                            Locale.forLanguageTag("es-ES"),
                            "%.2f %%", fila.porcentajeOcupacion());
            modelo.addRow(new Object[] {
                fila.agendaId(),
                fila.medicoId(),
                fila.fecha(),
                fila.huecosOcupados(),
                fila.capacidad(),
                porcentaje
            });
        }

        if (informe.agendas().isEmpty()) {
            mostrarMensaje(
                    "No hay agendas en el periodo seleccionado");
        } else {
            mostrarMensaje("Informe generado correctamente");
        }
    }

    private static String mensajeError(Throwable error) {
        if (error == null || error.getMessage() == null
                || error.getMessage().isBlank()) {
            return "No se pudo generar el informe";
        }
        return error.getMessage();
    }

    private void limpiarResultados() {
        modelo.setRowCount(0);
    }

    private void cambiarFormularioHabilitado(boolean habilitado) {
        desde.setEnabled(habilitado);
        hasta.setEnabled(habilitado);
        medicoId.setEnabled(habilitado);
        agendaId.setEnabled(habilitado);
        consultar.setEnabled(habilitado);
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
