package informe;

/**
 * CU15 - Datos que envia el medico para crear un informe (cuerpo de POST /informes, D-050).
 * La solicitud es un Long para detectar si falta en el JSON; las recomendaciones son opcionales (D-049).
 */
public record DatosCreacionInforme(
        Long solicitudId,
        String hallazgos,
        String conclusion,
        String recomendaciones) {
}
