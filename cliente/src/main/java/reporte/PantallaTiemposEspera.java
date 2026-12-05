package reporte;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.util.Locale;
import java.util.concurrent.ExecutionException;

import javax.swing.JButton;
import javax.swing.JComboBox;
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
import solicitud.Prioridad;

/** Pantalla de informes de tiempos de espera de CU31 (D-063). */
public class PantallaTiemposEspera extends JPanel {

    private static final long serialVersionUID = 1L;
    private static final String TODAS_LAS_PRIORIDADES =
            "Todas las prioridades";

    private final TiemposEsperaService servicio;
    private final Usuario usuario;
    private final boolean asincrono;

    private final JTextField desde = new JTextField(10);
    private final JTextField hasta = new JTextField(10);
    private final JTextField tipoPruebaId = new JTextField(5);
    private final JComboBox<String> prioridad = new JComboBox<>(
            new String[] {
                TODAS_LAS_PRIORIDADES,
                Prioridad.URGENTE.name(),
                Prioridad.PREFERENTE.name(),
                Prioridad.ORDINARIA.name()
            });
    private final JButton consultar =
            new JButton("Consultar informe");
    private final JLabel mensaje = new JLabel(" ");

    private final DefaultTableModel modelo =
            new DefaultTableModel(
                    new Object[] {
                        "Tipo de prueba", "Prioridad",
                        "Con cita", "Media con cita (días)",
                        "Pendientes", "Media pendiente (días)"
                    }, 0) {
                private static final long serialVersionUID = 1L;

                @Override
                public boolean isCellEditable(
                        int fila, int columna) {
                    return false;
                }
            };
    private final JTable tabla = new JTable(modelo);

    public PantallaTiemposEspera(
            TiemposEsperaService servicio,
            Usuario usuario) {
        this(servicio, usuario, false);
    }

    public PantallaTiemposEspera(
            TiemposEsperaService servicio,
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
        tipoPruebaId.setName("tipoPruebaId");
        prioridad.setName("prioridad");
        consultar.setName("consultar");
        tabla.setName("tablaTiemposEspera");
        tabla.setFillsViewportHeight(true);

        consultar.addActionListener(evento -> consultarInforme());

        JPanel formulario = new JPanel(new GridLayout(2, 5, 6, 4));
        formulario.add(new JLabel("Desde (AAAA-MM-DD)"));
        formulario.add(desde);
        formulario.add(new JLabel("Hasta (AAAA-MM-DD)"));
        formulario.add(hasta);
        formulario.add(consultar);
        formulario.add(new JLabel("Tipo de prueba (ID, opcional)"));
        formulario.add(tipoPruebaId);
        formulario.add(new JLabel("Prioridad (opcional)"));
        formulario.add(prioridad);
        formulario.add(new JLabel());

        add(formulario, BorderLayout.NORTH);
        add(new JScrollPane(tabla), BorderLayout.CENTER);
        add(mensaje, BorderLayout.SOUTH);
        mostrarMensaje(
                "Selecciona un periodo y, si quieres, filtra por tipo o prioridad");
    }

    private void consultarInforme() {
        limpiarResultados();

        final LocalDate fechaDesde;
        final LocalDate fechaHasta;
        final Long filtroTipoPrueba;
        final Prioridad filtroPrioridad;
        try {
            fechaDesde = ValidadorTiemposEspera.leerFecha(
                    desde.getText());
            fechaHasta = ValidadorTiemposEspera.leerFecha(
                    hasta.getText());
            ValidadorTiemposEspera.validarPeriodo(
                    fechaDesde, fechaHasta);
            filtroTipoPrueba =
                    ValidadorTiemposEspera.leerTipoPruebaId(
                            tipoPruebaId.getText());
            String seleccion = (String) prioridad.getSelectedItem();
            filtroPrioridad = TODAS_LAS_PRIORIDADES.equals(seleccion)
                    ? null
                    : Prioridad.valueOf(seleccion);
        } catch (IllegalArgumentException e) {
            mostrarError(e.getMessage());
            return;
        }

        cambiarFormularioHabilitado(false);
        mostrarMensaje("Consultando informe...");
        if (asincrono) {
            consultarEnSegundoPlano(
                    fechaDesde, fechaHasta,
                    filtroTipoPrueba, filtroPrioridad);
            return;
        }

        try {
            mostrar(servicio.consultar(
                    usuario, fechaDesde, fechaHasta,
                    filtroTipoPrueba, filtroPrioridad));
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
            Long filtroTipoPrueba,
            Prioridad filtroPrioridad) {
        new SwingWorker<InformeTiemposEspera, Void>() {
            @Override
            protected InformeTiemposEspera doInBackground()
                    throws Exception {
                return servicio.consultar(
                        usuario, fechaDesde, fechaHasta,
                        filtroTipoPrueba, filtroPrioridad);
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

    private void mostrar(InformeTiemposEspera informe) {
        if (informe == null) {
            mostrarError("No se ha recibido ningún informe");
            return;
        }
        for (InformeTiemposEspera.GrupoTiemposEspera grupo
                : informe.grupos()) {
            modelo.addRow(new Object[] {
                grupo.tipoPruebaId(),
                grupo.prioridad(),
                grupo.solicitudesConCita(),
                formatearMedia(grupo.mediaDiasConCita()),
                grupo.solicitudesPendientes(),
                formatearMedia(grupo.mediaDiasPendientes())
            });
        }

        if (informe.grupos().isEmpty()) {
            mostrarMensaje(
                    "No hay solicitudes en el periodo seleccionado");
        } else {
            mostrarMensaje("Informe generado correctamente");
        }
    }

    private static String formatearMedia(Double media) {
        return media == null
                ? "Sin datos"
                : String.format(
                        Locale.forLanguageTag("es-ES"),
                        "%.2f días", media);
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
        tipoPruebaId.setEnabled(habilitado);
        prioridad.setEnabled(habilitado);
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
