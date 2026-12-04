package encuesta;

/**
 * CU08: Datos que envía el paciente al valorar una prueba.
 */

public record DatosEncuesta(
        Long citaId,
        Integer puntuacion,
        String comentario) {
}
