package informe;

/**
 * CU15 - Cliente. Datos que envia el medico para crear el informe de una prueba realizada
 * (cuerpo de POST /informes, D-050). Las recomendaciones son opcionales (D-049).
 */
public record DatosCreacionInforme(
        long solicitudId,
        String hallazgos,
        String conclusion,
        String recomendaciones) {
}
