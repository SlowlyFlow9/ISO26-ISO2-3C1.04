package integracion;

/** Error de comunicación o validación de la integración con la HCE (CU46). */
public class HceException extends Exception {

    private final int estado;

    public HceException(int estado, String mensaje) {
        super(mensaje);
        this.estado = estado;
    }

    public int getEstado() {
        return estado;
    }
}
