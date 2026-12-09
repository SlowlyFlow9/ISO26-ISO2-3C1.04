package permiso;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javax.swing.table.AbstractTableModel;

import rol.RolSistema;

/**
 * CU39 - Cliente. Datos de la tabla de roles de la pantalla de permisos y textos del historial.
 */
public class ModeloTablaRolesPermisos extends AbstractTableModel {

    static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private static final String[] COLUMNAS = { "Rol", "Descripción", "Básico", "Activo" };

    private final List<RolSistema> roles = new ArrayList<>();

    public void setRoles(List<RolSistema> nuevos) {
        roles.clear();
        if (nuevos != null) roles.addAll(nuevos);
        fireTableDataChanged();
    }

    public RolSistema getRol(int fila) {
        return fila < 0 || fila >= roles.size() ? null : roles.get(fila);
    }

    //Fila de un rol por su id; -1 si no esta en la tabla
    public int filaDe(long rolId) {
        for (int i = 0; i < roles.size(); i++) {
            if (roles.get(i).id() == rolId) return i;
        }
        return -1;
    }

    @Override
    public int getRowCount() {
        return roles.size();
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
        RolSistema rol = roles.get(fila);
        return switch (columna) {
            case 0 -> rol.nombre();
            case 1 -> rol.descripcion() == null ? "" : rol.descripcion();
            case 2 -> rol.basico() ? "Sí" : "No";
            case 3 -> rol.activo() ? "Sí" : "No";
            default -> "";
        };
    }

    /**
     * Texto del historial de cambios de permisos de un rol. Los permisos se muestran por su nombre
     * cuando se conocen; si no, por su codigo.
     */
    public static String textoHistorial(String nombreRol, List<CambioPermisos> cambios,
            Map<String, String> nombresPermisos) {

        if (cambios == null || cambios.isEmpty()) {
            return "El rol " + nombreRol + " no tiene cambios de permisos.";
        }
        StringBuilder texto = new StringBuilder("Cambios de permisos del rol ").append(nombreRol).append(':');
        for (CambioPermisos c : cambios) {
            texto.append("\n\n")
                    .append(c.fechaCambio() == null ? "" : c.fechaCambio().format(FORMATO_FECHA))
                    .append(" · ").append(c.realizadoPor()).append('\n')
                    .append("Antes: ").append(nombres(c.permisosAnteriores(), nombresPermisos)).append('\n')
                    .append("Después: ").append(nombres(c.permisosNuevos(), nombresPermisos));
        }
        return texto.toString();
    }

    private static String nombres(List<String> codigos, Map<String, String> nombresPermisos) {
        if (codigos == null || codigos.isEmpty()) {
            return "sin permisos";
        }
        List<String> nombres = new ArrayList<>();
        for (String codigo : codigos) nombres.add(nombresPermisos.getOrDefault(codigo, codigo));
        return String.join(", ", nombres);
    }
}
