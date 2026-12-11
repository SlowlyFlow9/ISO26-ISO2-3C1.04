package integracion;

/** Datos que puede modificar el administrador. */
public record DatosSistemaHospitalario(
        String nombre,
        String tipo,
        String url,
        boolean activo) {
}
