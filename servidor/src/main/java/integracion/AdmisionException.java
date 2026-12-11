package integracion;

/** Excepción producida durante la sincronización con admisión (CU47). */
public class AdmisionException extends Exception {

    private final int estado;

    public AdmisionException(int estado, String mensaje) {
        super(mensaje);
        this.estado = estado;
    }

    public int getEstado() {
        return estado;
    }
}