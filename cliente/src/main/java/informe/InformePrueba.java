package informe;

import java.time.LocalDateTime;

/**
 * CU15 - Cliente. Informe de una prueba realizada, tal como lo devuelve el servidor (D-049).
 * El id, quien lo hizo y la fecha los asigna el servidor (D-017).
 */
public record InformePrueba(
        long id,
        long solicitudId,
        long pacienteId,
        long tipoPruebaId,
        String hallazgos,
        String conclusion,
        String recomendaciones,
        String realizadoPor,
        LocalDateTime fechaCreacion) {
}
