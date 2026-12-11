package integracion;

/** Datos de un paciente recibidos desde el sistema de admisión. */
public record DatosPacienteAdmision(
        String nombre,
        String apellidos,
        String dni,
        String fechaNacimiento,
        String telefono,
        String email,
        String direccion,
        String numeroTarjetaSanitaria) {
}