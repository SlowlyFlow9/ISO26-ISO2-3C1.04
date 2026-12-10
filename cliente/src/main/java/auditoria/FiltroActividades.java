package auditoria;

import java.time.LocalDate;

/**
 * CU40 - Cliente. Filtros opcionales de la consulta de actividades (D-067):
 * usuario, recurso e intervalo de fechas (ambas incluidas). Un valor nulo no filtra.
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
