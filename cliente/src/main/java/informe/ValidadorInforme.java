package informe;

import java.util.ArrayList;
import java.util.List;

/**
 * CU15 - Cliente. Valida el formato de un informe antes de enviarlo.
 * Solo comprueba el formato (D-013); las reglas de negocio las aplica el servidor (D-049).
 */
public final class ValidadorInforme {

    /** Longitud maxima de cada texto del informe (D-049). */
    public static final int MAXIMO_CARACTERES = 2000;

    private ValidadorInforme() { }

    /** Devuelve la lista de errores; vacia si el informe tiene un formato valido. */
    public static List<String> validar(DatosCreacionInforme datos) {

        List<String> errores = new ArrayList<>();
        if (datos == null) {
            errores.add("Faltan los datos del informe");
            return errores;
        }
        if (datos.solicitudId() <= 0) {
            errores.add("Selecciona la prueba que vas a informar");
        }

        if (vacio(datos.hallazgos())) {
            errores.add("Los hallazgos son obligatorios");
        } else if (demasiadoLargo(datos.hallazgos())) {
            errores.add("Los hallazgos no pueden superar " + MAXIMO_CARACTERES + " caracteres");
        }

        if (vacio(datos.conclusion())) {
            errores.add("La conclusión es obligatoria");
        } else if (demasiadoLargo(datos.conclusion())) {
            errores.add("La conclusión no puede superar " + MAXIMO_CARACTERES + " caracteres");
        }

        //Las recomendaciones son opcionales, pero tienen el mismo maximo
        if (!vacio(datos.recomendaciones()) && demasiadoLargo(datos.recomendaciones())) {
            errores.add("Las recomendaciones no pueden superar " + MAXIMO_CARACTERES + " caracteres");
        }
        return errores;
    }

    private static boolean vacio(String texto) {
        return texto == null || texto.isBlank();
    }

    private static boolean demasiadoLargo(String texto) {
        return texto.trim().length() > MAXIMO_CARACTERES;
    }
}
