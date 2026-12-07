package integracion;

/** Configuración de un sistema hospitalario externo (CU42). */
public record SistemaHospitalario(
        long id,
        String nombre,
        String tipo,
        String url,
        boolean activo) {
}
