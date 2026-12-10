package integracion;

/** Error durante el intercambio con el RIS. */
public class RisException extends Exception {

    private final int estado;

    public RisException(int estado, String mensaje) {
        super(mensaje);
        this.estado = estado;
    }

    public int getEstado() {
        return estado;
    }
}
