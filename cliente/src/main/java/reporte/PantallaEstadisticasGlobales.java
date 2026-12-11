package reporte;

import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.util.concurrent.ExecutionException;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingWorker;

import paciente.SinPermisoException;
import paciente.Usuario;

/** Pantalla de estadísticas globales del sistema (CU43). */
public class PantallaEstadisticasGlobales extends JPanel {

    private final EstadisticasGlobalesService servicio;

    private final Usuario usuario;

    private final boolean mostrarDialogos;

    private final JButton btnGenerar =
            new JButton("Generar / actualizar estadísticas");

    private final JLabel lblEstado =
            new JLabel("Pulse el botón para consultar las estadísticas");

    private final JLabel totalPacientes =
            indicador("totalPacientes");

    private final JLabel pacientesActivos =
            indicador("pacientesActivos");

    private final JLabel pacientesInactivos =
            indicador("pacientesInactivos");

    private final JLabel totalSolicitudes =
            indicador("totalSolicitudes");

    private final JLabel solicitudesPendientes =
            indicador("solicitudesPendientes");

    private final JLabel solicitudesCitadas =
            indicador("solicitudesCitadas");

    private final JLabel solicitudesRealizadas =
            indicador("solicitudesRealizadas");

    private final JLabel solicitudesAnuladas =
            indicador("solicitudesAnuladas");

    private final JLabel totalCitas =
            indicador("totalCitas");

    private final JLabel citasProgramadas =
            indicador("citasProgramadas");

    private final JLabel citasConfirmadas =
            indicador("citasConfirmadas");

    private final JLabel citasCanceladas =
            indicador("citasCanceladas");

    private final JLabel citasRealizadas =
            indicador("citasRealizadas");

    public PantallaEstadisticasGlobales(
            EstadisticasGlobalesService servicio,
            Usuario usuario) {

        this(servicio, usuario, true);
    }

    public PantallaEstadisticasGlobales(
            EstadisticasGlobalesService servicio,
            Usuario usuario,
            boolean mostrarDialogos) {

        this.servicio = servicio;

        this.usuario = usuario;

        this.mostrarDialogos = mostrarDialogos;

        construirInterfaz();
    }

    private void construirInterfaz() {

        setName("pantallaEstadisticasGlobales");

        setLayout(new BorderLayout(10, 10));

        setBorder(BorderFactory.createEmptyBorder(
                15, 15, 15, 15));

        JPanel cabecera = new JPanel(new BorderLayout());

        JLabel titulo = new JLabel(
                "Estadísticas globales del sistema");

        titulo.setName("tituloEstadisticas");

        btnGenerar.setName("btnGenerar");

        lblEstado.setName("lblEstado");

        cabecera.add(titulo, BorderLayout.WEST);

        cabecera.add(btnGenerar, BorderLayout.EAST);

        add(cabecera, BorderLayout.NORTH);

        JPanel contenido = new JPanel(
                new GridLayout(1, 3, 10, 10));

        JPanel pacientes = crearGrupo("Pacientes");

        agregarIndicador(pacientes,
                "Total:", totalPacientes);

        agregarIndicador(pacientes,
                "Activos:", pacientesActivos);

        agregarIndicador(pacientes,
                "Inactivos:", pacientesInactivos);

        JPanel solicitudes = crearGrupo(
                "Solicitudes de pruebas");

        agregarIndicador(solicitudes,
                "Total:", totalSolicitudes);

        agregarIndicador(solicitudes,
                "Pendientes:", solicitudesPendientes);

        agregarIndicador(solicitudes,
                "Citadas:", solicitudesCitadas);

        agregarIndicador(solicitudes,
                "Realizadas:", solicitudesRealizadas);

        agregarIndicador(solicitudes,
                "Anuladas:", solicitudesAnuladas);

        JPanel citas = crearGrupo("Citas");

        agregarIndicador(citas,
                "Total:", totalCitas);

        agregarIndicador(citas,
                "Programadas:", citasProgramadas);

        agregarIndicador(citas,
                "Confirmadas:", citasConfirmadas);

        agregarIndicador(citas,
                "Canceladas:", citasCanceladas);

        agregarIndicador(citas,
                "Realizadas:", citasRealizadas);

        contenido.add(pacientes);

        contenido.add(solicitudes);

        contenido.add(citas);

        add(contenido, BorderLayout.CENTER);

        add(lblEstado, BorderLayout.SOUTH);

        btnGenerar.addActionListener(
                evento -> generarEstadisticas());

        try {

            ValidadorEstadisticasGlobales
                    .comprobarPermiso(usuario);

        } catch (SinPermisoException e) {

            btnGenerar.setEnabled(false);

            lblEstado.setText(e.getMessage());
        }
    }

    private static JLabel indicador(String nombre) {

        JLabel etiqueta = new JLabel("-");

        etiqueta.setName(nombre);

        return etiqueta;
    }

    private static JPanel crearGrupo(String titulo) {

        JPanel grupo = new JPanel();

        grupo.setName("grupo" + titulo);

        grupo.setLayout(new GridLayout(5, 2, 8, 8));

        grupo.setBorder(
                BorderFactory.createTitledBorder(titulo));

        return grupo;
    }

    private static void agregarIndicador(
            JPanel grupo,
            String texto,
            JLabel valor) {

        JLabel etiqueta = new JLabel(texto);

        etiqueta.setName("etiqueta_" + valor.getName());

        grupo.add(etiqueta);

        grupo.add(valor);
    }

    private void generarEstadisticas() {

        btnGenerar.setEnabled(false);

        lblEstado.setText("Consultando estadísticas...");

        new SwingWorker<EstadisticasGlobales, Void>() {

            @Override
            protected EstadisticasGlobales doInBackground()
                    throws Exception {

                return servicio
                        .generarEstadisticasGlobales(usuario);
            }

            @Override
            protected void done() {

                try {

                    EstadisticasGlobales datos = get();

                    mostrarEstadisticas(datos);

                } catch (InterruptedException e) {

                    Thread.currentThread().interrupt();

                    mostrarError("La consulta fue interrumpida");

                } catch (ExecutionException e) {

                    mostrarError(e.getCause().getMessage());

                } finally {

                    btnGenerar.setEnabled(true);
                }
            }
        }.execute();
    }

    void mostrarEstadisticas(EstadisticasGlobales datos) {

        if (datos == null) {

            mostrarError(
                    "No se recibieron estadísticas del servidor");

            return;
        }

        totalPacientes.setText(
                String.valueOf(datos.totalPacientes()));

        pacientesActivos.setText(
                String.valueOf(datos.pacientesActivos()));

        pacientesInactivos.setText(
                String.valueOf(datos.pacientesInactivos()));

        totalSolicitudes.setText(
                String.valueOf(datos.totalSolicitudes()));

        solicitudesPendientes.setText(
                String.valueOf(datos.solicitudesPendientes()));

        solicitudesCitadas.setText(
                String.valueOf(datos.solicitudesCitadas()));

        solicitudesRealizadas.setText(
                String.valueOf(datos.solicitudesRealizadas()));

        solicitudesAnuladas.setText(
                String.valueOf(datos.solicitudesAnuladas()));

        totalCitas.setText(
                String.valueOf(datos.totalCitas()));

        citasProgramadas.setText(
                String.valueOf(datos.citasProgramadas()));

        citasConfirmadas.setText(
                String.valueOf(datos.citasConfirmadas()));

        citasCanceladas.setText(
                String.valueOf(datos.citasCanceladas()));

        citasRealizadas.setText(
                String.valueOf(datos.citasRealizadas()));

        if (datos.totalPacientes() == 0
                && datos.totalSolicitudes() == 0
                && datos.totalCitas() == 0) {

            lblEstado.setText(
                    "No hay datos registrados en el sistema");

        } else {

            lblEstado.setText(
                    "Estadísticas actualizadas correctamente");
        }
    }

    private void mostrarError(String mensaje) {

        if (mensaje == null || mensaje.isBlank()) {

            mensaje = "No se pudieron consultar las estadísticas";
        }

        lblEstado.setText("Error: " + mensaje);

        if (mostrarDialogos) {

            JOptionPane.showMessageDialog(
                    this,
                    mensaje,
                    "Error",
                    JOptionPane.ERROR_MESSAGE);
        }
    }
}