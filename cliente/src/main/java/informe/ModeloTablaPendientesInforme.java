package informe;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import javax.swing.table.AbstractTableModel;

/**
 * CU15 - Cliente. Datos de la tabla de pruebas realizadas pendientes de informe.
 */
public class ModeloTablaPendientesInforme extends AbstractTableModel {

    static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private static final String[] COLUMNAS = {
        "Solicitud", "Paciente", "Tipo de prueba", "Fecha de solicitud"
    };

    private final List<SolicitudPendienteInforme> solicitudes = new ArrayList<>();

    public void setSolicitudes(List<SolicitudPendienteInforme> nuevas) {
        solicitudes.clear();
        if (nuevas != null) solicitudes.addAll(nuevas);
        fireTableDataChanged();
    }

    public SolicitudPendienteInforme getSolicitud(int fila) {
        return fila < 0 || fila >= solicitudes.size() ? null : solicitudes.get(fila);
    }

    @Override
    public int getRowCount() {
        return solicitudes.size();
    }

    @Override
    public int getColumnCount() {
        return COLUMNAS.length;
    }

    @Override
    public String getColumnName(int columna) {
        return COLUMNAS[columna];
    }

    @Override
    public Object getValueAt(int fila, int columna) {
        SolicitudPendienteInforme s = solicitudes.get(fila);
        return switch (columna) {
            case 0 -> s.solicitudId();
            case 1 -> s.pacienteId();
            case 2 -> "ID " + s.tipoPruebaId();
            case 3 -> s.fechaSolicitud() == null ? "" : s.fechaSolicitud().format(FORMATO_FECHA);
            default -> "";
        };
    }
}
