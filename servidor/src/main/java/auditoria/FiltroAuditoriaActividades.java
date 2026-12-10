package auditoria;

import java.io.IOException;

import com.sun.net.httpserver.Filter;
import com.sun.net.httpserver.HttpExchange;

/**
 * CU40 - Filtro HTTP que registra las actividades de los usuarios (D-067).
 * Deja que la ruta atienda la peticion y despues pasa al servicio el metodo, la ruta y el codigo
 * de la respuesta; el servicio decide si se registra. No lee el cuerpo de la peticion.
 */
final class FiltroAuditoriaActividades extends Filter {

    private final AuditoriaActividadesService servicio;

    FiltroAuditoriaActividades(AuditoriaActividadesService servicio) {
        this.servicio = servicio;
    }

    @Override
    public String description() {
        return "Registra las operaciones que modifican datos";
    }

    @Override
    public void doFilter(HttpExchange exchange, Chain cadena) throws IOException {
        cadena.doFilter(exchange);
        try {
            servicio.registrar(
                    exchange.getRequestHeaders().getFirst("X-Usuario"),
                    exchange.getRequestHeaders().getFirst("X-Rol"),
                    exchange.getRequestMethod(),
                    exchange.getRequestURI().getPath(),
                    exchange.getResponseCode());
        } catch (RuntimeException e) {
            //Un fallo al auditar no debe afectar a la respuesta, que ya se ha enviado
        }
    }
}
