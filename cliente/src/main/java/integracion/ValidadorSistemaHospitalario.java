package integracion;

import java.net.URI;

/** Validación de los datos de configuración de CU42 (D-013). */
public final class ValidadorSistemaHospitalario {

    private ValidadorSistemaHospitalario() {
    }

    public static DatosSistemaHospitalario validar(
            String nombre,
            String tipo,
            String url,
            boolean activo) {
        if (nombre == null || nombre.isBlank()) {
            throw new IllegalArgumentException(
                    "El nombre es obligatorio");
        }
        if (tipo == null || tipo.isBlank()) {
            throw new IllegalArgumentException(
                    "El tipo es obligatorio");
        }
        if (url == null || url.isBlank()) {
            throw new IllegalArgumentException(
                    "La URL es obligatoria");
        }
        if (!urlValida(url)) {
            throw new IllegalArgumentException(
                    "La URL debe ser absoluta, usar HTTP o HTTPS "
                    + "y no incluir credenciales, consulta ni fragmento");
        }
        return new DatosSistemaHospitalario(
                nombre.trim(), tipo.trim(), url.trim(), activo);
    }

    private static boolean urlValida(String texto) {
        try {
            URI uri = URI.create(texto.trim());
            String esquema = uri.getScheme();
            return uri.isAbsolute()
                    && esquema != null
                    && (esquema.equalsIgnoreCase("http")
                            || esquema.equalsIgnoreCase("https"))
                    && uri.getHost() != null
                    && uri.getUserInfo() == null
                    && uri.getQuery() == null
                    && uri.getFragment() == null;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }
}
