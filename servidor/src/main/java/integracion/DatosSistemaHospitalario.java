package integracion;

/** Datos que puede configurar el administrador para un sistema externo. */
public record DatosSistemaHospitalario(
        String nombre,
        String tipo,
        String url,
        boolean activo) {
}
