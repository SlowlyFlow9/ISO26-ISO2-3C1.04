package integracion;

/** Resultado de la sincronización de pacientes (CU47, D-073). */
public record ResultadoSincronizacionAdmision(
        int incorporados,
        int actualizados,
        int sinCambios) {
}