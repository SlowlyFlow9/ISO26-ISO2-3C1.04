package auditoria;

/**
 * CU40 - Cliente. Resultado de una actividad auditada (D-067):
 * CORRECTA (respuesta 2xx) o DENEGADA (403, sin permiso).
 */
public enum ResultadoActividad {

    CORRECTA("Correcta"),
    DENEGADA("Denegada");

    private final String texto;

    ResultadoActividad(String texto) {
        this.texto = texto;
    }

    @Override
    public String toString() {
        return texto;
    }
}
