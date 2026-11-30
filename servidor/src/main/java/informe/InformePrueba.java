package informe;

import java.time.LocalDateTime;

/**
 * CU15 - Informe de una prueba realizada (D-049): solicitud, paciente y tipo de prueba copiados
 * de la solicitud, hallazgos, conclusion, recomendaciones opcionales, quien lo hizo y cuando (D-017).
 * Una vez creado no se modifica.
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

    //Devuelve una copia del informe con otro id (lo asigna el repositorio)
    public InformePrueba conId(long nuevoId) {
        return new InformePrueba(nuevoId, solicitudId, pacienteId, tipoPruebaId, hallazgos,
                conclusion, recomendaciones, realizadoPor, fechaCreacion);
    }
}
