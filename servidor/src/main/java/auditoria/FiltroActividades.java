package auditoria;

import java.time.LocalDate;

/**
 * CU40 - Filtros opcionales de la consulta de actividades (D-067): usuario (sin distinguir mayusculas),
 * recurso e intervalo de fechas con los dos extremos incluidos. Un valor nulo no filtra.
 */
public record FiltroActividades(
        String usuario,
        String recurso,
        LocalDate desde,
        LocalDate hasta) {

    /** Filtro sin restricciones: todas las actividades. */
    public static FiltroActividades sinFiltros() {
        return new FiltroActividades(null, null, null, null);
    }
}
