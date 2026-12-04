package encuesta;

/**
 * CU08: La prueba no está realizada o ya tiene encuesta.
 */

public class CitaNoValorableException extends Exception {

    public CitaNoValorableException(String mensaje) {
        super(mensaje);
    }
}
