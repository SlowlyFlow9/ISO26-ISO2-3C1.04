package auditoria;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.List;

/**
 * CU40 - Cliente. Valida el formato de los filtros de la auditoria de actividades antes de enviarlos.
 * Solo comprueba el formato de las fechas y su orden (D-013); todos los filtros son opcionales.
 */
public final class ValidadorFiltroActividades {

    /** Formato de las fechas en la pantalla: dia/mes/año, con fechas que existan de verdad. */
    public static final DateTimeFormatter FORMATO_FECHA =
            DateTimeFormatter.ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);

    private ValidadorFiltroActividades() { }

    /** Devuelve la lista de errores; vacia si los filtros tienen un formato valido. */
    public static List<String> validar(String desde, String hasta) {
        List<String> errores = new ArrayList<>();
        LocalDate fechaDesde = null;
        LocalDate fechaHasta = null;
        try {
            fechaDesde = leerFecha(desde);
        } catch (DateTimeParseException e) {
            errores.add("La fecha desde debe tener el formato dd/MM/aaaa");
        }
        try {
            fechaHasta = leerFecha(hasta);
        } catch (DateTimeParseException e) {
            errores.add("La fecha hasta debe tener el formato dd/MM/aaaa");
        }
        if (fechaDesde != null && fechaHasta != null && fechaDesde.isAfter(fechaHasta)) {
            errores.add("La fecha desde no puede ser posterior a la fecha hasta");
        }
        return errores;
    }

    /** Crea el filtro a partir de los textos de la pantalla ya validados; un texto vacio no filtra. */
    public static FiltroActividades crearFiltro(String usuario, String recurso, String desde, String hasta) {
        if (!validar(desde, hasta).isEmpty()) {
            throw new IllegalArgumentException("Los filtros de la consulta no son válidos");
        }
        return new FiltroActividades(textoOpcional(usuario), textoOpcional(recurso),
                leerFecha(desde), leerFecha(hasta));
    }

    //Fecha opcional: vacia es null; si no, debe tener el formato dd/MM/aaaa
    private static LocalDate leerFecha(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        return LocalDate.parse(texto.trim(), FORMATO_FECHA);
    }

    private static String textoOpcional(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }
}
