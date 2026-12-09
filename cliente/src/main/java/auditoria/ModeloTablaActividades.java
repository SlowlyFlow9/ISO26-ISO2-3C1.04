package auditoria;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import javax.swing.table.AbstractTableModel;

/**
 * CU40 - Cliente. Datos de la tabla de la pantalla de auditoria de actividades.
 */
public class ModeloTablaActividades extends AbstractTableModel {

    static final DateTimeFormatter FORMATO_FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    private static final String[] COLUMNAS = {
        "Fecha y hora", "Usuario", "Rol", "Operación", "Recurso", "Id", "Resultado"
    };

    private final List<ActividadUsuario> actividades = new ArrayList<>();

    public void setActividades(List<ActividadUsuario> nuevas) {
        actividades.clear();
        if (nuevas != null) actividades.addAll(nuevas);
        fireTableDataChanged();
    }

    public ActividadUsuario getActividad(int fila) {
        return fila < 0 || fila >= actividades.size() ? null : actividades.get(fila);
    }

    @Override
    public int getRowCount() {
        return actividades.size();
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
        ActividadUsuario a = actividades.get(fila);
        return switch (columna) {
            case 0 -> a.fechaHora() == null ? "" : a.fechaHora().format(FORMATO_FECHA_HORA);
            case 1 -> a.usuario() == null ? "" : a.usuario();
            case 2 -> a.rol() == null ? "" : a.rol();
            case 3 -> a.operacion() == null ? "" : a.operacion().toString();
            case 4 -> a.recurso() == null ? "" : a.recurso();
            case 5 -> a.recursoId() == null ? "" : a.recursoId().toString();
            case 6 -> a.resultado() == null ? "" : a.resultado().toString();
            default -> "";
        };
    }
}
