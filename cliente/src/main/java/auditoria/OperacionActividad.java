package auditoria;

/**
 * CU40 - Cliente. Tipo de operacion de una actividad auditada (D-067):
 * ALTA (POST), MODIFICACION (PUT) o BAJA (DELETE).
 */
public enum OperacionActividad {

    ALTA("Alta"),
    MODIFICACION("Modificación"),
    BAJA("Baja");

    private final String texto;

    OperacionActividad(String texto) {
        this.texto = texto;
    }

    @Override
    public String toString() {
        return texto;
    }
}
