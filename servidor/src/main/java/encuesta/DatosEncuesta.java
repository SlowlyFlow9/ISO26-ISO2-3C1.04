package encuesta;

/**
 * CU08: datos que envía el paciente al responder una encuesta.
 */
public record DatosEncuesta(
        Long citaId,
        Integer puntuacion,
        String comentario) {
}
