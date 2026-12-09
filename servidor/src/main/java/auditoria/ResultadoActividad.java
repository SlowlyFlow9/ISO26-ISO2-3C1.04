package auditoria;

/**
 * CU40 - Resultado de una actividad auditada (D-067), segun el codigo de la respuesta HTTP:
 * CORRECTA (2xx) o DENEGADA (403). El resto de respuestas no se registra.
 */
public enum ResultadoActividad {

    CORRECTA,
    DENEGADA;

    /** Resultado que corresponde a un codigo HTTP; null si no se registra (400, 404, 409, 500...). */
    public static ResultadoActividad desdeCodigo(int codigo) {
        if (codigo >= 200 && codigo < 300) {
            return CORRECTA;
        }
        return codigo == 403 ? DENEGADA : null;
    }
}
