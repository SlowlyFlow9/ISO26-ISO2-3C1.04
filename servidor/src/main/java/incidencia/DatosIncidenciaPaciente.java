package incidencia;

/**
 * CU07: Datos enviados para comunicar una incidencia
 */

public record DatosIncidenciaPaciente(
        String descripcion,
        Long citaId) {
}
