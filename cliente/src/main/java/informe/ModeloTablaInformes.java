package informe;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import javax.swing.table.AbstractTableModel;

/**
 * CU16 - Cliente. Datos de la tabla de informes de un paciente y texto del informe completo.
 */
public class ModeloTablaInformes extends AbstractTableModel {

    static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private static final String[] COLUMNAS = {
        "Informe", "Solicitud", "Tipo de prueba", "Médico", "Fecha"
    };

    private final List<ResumenInforme> informes = new ArrayList<>();

    public void setInformes(List<ResumenInforme> nuevos) {
        informes.clear();
        if (nuevos != null) informes.addAll(nuevos);
        fireTableDataChanged();
    }

    public ResumenInforme getInforme(int fila) {
        return fila < 0 || fila >= informes.size() ? null : informes.get(fila);
    }

    @Override
    public int getRowCount() {
        return informes.size();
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
        ResumenInforme i = informes.get(fila);
        return switch (columna) {
            case 0 -> i.id();
            case 1 -> i.solicitudId();
            case 2 -> "ID " + i.tipoPruebaId();
            case 3 -> i.realizadoPor();
            case 4 -> i.fechaCreacion() == null ? "" : i.fechaCreacion().format(FORMATO_FECHA);
            default -> "";
        };
    }

    /** Texto de solo lectura con el contenido completo de un informe. */
    public static String textoInforme(InformePrueba informe) {
        StringBuilder texto = new StringBuilder()
                .append("Informe ").append(informe.id())
                .append(" · solicitud ").append(informe.solicitudId())
                .append(" · tipo de prueba ID ").append(informe.tipoPruebaId()).append('\n')
                .append("Médico: ").append(informe.realizadoPor())
                .append(" · ").append(informe.fechaCreacion() == null
                        ? "" : informe.fechaCreacion().format(FORMATO_FECHA))
                .append("\n\nHallazgos:\n").append(informe.hallazgos())
                .append("\n\nConclusión:\n").append(informe.conclusion())
                .append("\n\nRecomendaciones:\n").append(informe.recomendaciones() == null
                        || informe.recomendaciones().isBlank() ? "Sin recomendaciones" : informe.recomendaciones());
        return texto.toString();
    }
}
