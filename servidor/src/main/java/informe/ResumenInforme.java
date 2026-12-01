package informe;

import java.time.LocalDateTime;

/**
 * CU16 - Resumen de un informe en la lista de informes de un paciente, tal como lo devuelve
 * GET /informes?pacienteId= (D-051). No incluye los textos del informe, como ResumenImagenPrueba (D-043).
 */
public record ResumenInforme(
        long id,
        long solicitudId,
        long tipoPruebaId,
        String realizadoPor,
        LocalDateTime fechaCreacion) {

    public static ResumenInforme de(InformePrueba informe) {
        return new ResumenInforme(informe.id(), informe.solicitudId(), informe.tipoPruebaId(),
                informe.realizadoPor(), informe.fechaCreacion());
    }
}
