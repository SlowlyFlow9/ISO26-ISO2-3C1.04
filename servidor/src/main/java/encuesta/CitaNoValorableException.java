package encuesta;

/**
 * CU08: la cita no se puede valorar porque no está realizada o ya tiene encuesta (D-055).
 */
public class CitaNoValorableException extends Exception {

    public CitaNoValorableException(String mensaje) {
        super(mensaje);
    }
}
