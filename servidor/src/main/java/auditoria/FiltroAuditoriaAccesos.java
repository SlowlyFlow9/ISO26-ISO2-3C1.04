package auditoria;

import java.io.IOException;
import com.sun.net.httpserver.Filter;
import com.sun.net.httpserver.HttpExchange;

final class FiltroAuditoriaAccesos extends Filter {

    private final AuditoriaAccesosService servicio;

    FiltroAuditoriaAccesos(AuditoriaAccesosService servicio) {
        this.servicio = servicio;
    }

    @Override
    public String description() {
        return "Registra consultas a recursos clínicos";
    }

    @Override
    public void doFilter(
            HttpExchange exchange,
            Chain cadena) throws IOException {
        if (!"GET".equals(exchange.getRequestMethod())) {
            cadena.doFilter(exchange);
            return;
        }

        cadena.doFilter(exchange);

        int codigo = exchange.getResponseCode();
        ResultadoAcceso resultado;
        if (codigo >= 200 && codigo < 300) {
            resultado = ResultadoAcceso.PERMITIDO;
        } else if (codigo == 403) {
            resultado = ResultadoAcceso.DENEGADO;
        } else {
            return;
        }

        String usuario = exchange.getRequestHeaders()
                .getFirst("X-Usuario");
        String rol = exchange.getRequestHeaders()
                .getFirst("X-Rol");
        String recurso = exchange.getHttpContext().getPath();
        Long recursoId = leerRecursoId(exchange);

        servicio.registrar(
                usuario,
                rol,
                "GET",
                recurso,
                recursoId,
                resultado);
    }

    private static Long leerRecursoId(HttpExchange exchange) {
        String ruta = exchange.getRequestURI().getPath();
        String contexto = exchange.getHttpContext().getPath();
        String resto = ruta.startsWith(contexto)
                ? ruta.substring(contexto.length())
                : ruta;

        for (String segmento : resto.split("/")) {
            Long id = leerId(segmento);
            if (id != null) {
                return id;
            }
        }

        String consulta = exchange.getRequestURI().getRawQuery();
        if (consulta == null) {
            return null;
        }
        for (String parametro : consulta.split("&")) {
            int separador = parametro.indexOf('=');
            if (separador <= 0) {
                continue;
            }
            String nombre = parametro.substring(0, separador);
            if (nombre.endsWith("Id")
                    || nombre.equals("id")) {
                Long id = leerId(
                        parametro.substring(separador + 1));
                if (id != null) {
                    return id;
                }
            }
        }
        return null;
    }

    private static Long leerId(String valor) {
        try {
            long id = Long.parseLong(valor);
            return id > 0 ? id : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
