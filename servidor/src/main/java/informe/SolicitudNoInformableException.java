package informe;

/**
 * CU15: la solicitud no esta realizada o ya tiene informe, por lo que no se puede informar (D-049).
 * El servidor HTTP la traduce a 409.
 */
public class SolicitudNoInformableException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public SolicitudNoInformableException(String mensaje) {
        super(mensaje);
    }
}
