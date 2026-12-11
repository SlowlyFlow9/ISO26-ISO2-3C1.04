package auditoria;

/**
 * CU40 - Tipo de operacion de una actividad auditada (D-067), segun el metodo HTTP:
 * ALTA (POST), MODIFICACION (PUT o PATCH) y BAJA (DELETE).
 */
public enum OperacionActividad {

    ALTA,
    MODIFICACION,
    BAJA;

    /** Operacion que corresponde a un metodo HTTP; null si el metodo no modifica datos (GET, HEAD...). */
    public static OperacionActividad desdeMetodo(String metodo) {
        if (metodo == null) {
            return null;
        }
        return switch (metodo.toUpperCase()) {
            case "POST" -> ALTA;
            case "PUT", "PATCH" -> MODIFICACION;
            case "DELETE" -> BAJA;
            default -> null;
        };
    }
}
