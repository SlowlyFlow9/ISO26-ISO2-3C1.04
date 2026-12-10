package integracion;

/** Error al validar la identidad contra el SSO; lleva el código HTTP de la respuesta. */
public class SsoException extends Exception {

    private final int estado;

    public SsoException(int estado, String mensaje) {
        super(mensaje);
        this.estado = estado;
    }

    public int getEstado() {
        return estado;
    }
}
