package protocolo;

import java.io.IOException;

import com.google.gson.JsonParseException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import paciente.HttpJson;
import paciente.SinPermisoException;
import paciente.Usuario;

/**
 * CU34 - Rutas HTTP de los protocolos de prueba (D-077).
 *
 * GET    /protocolos?tipoPruebaId=n&activo=true
 * GET    /protocolos/{id}
 * POST   /protocolos
 * PUT    /protocolos/{id}
 * DELETE /protocolos/{id}
 */
public final class ProtocolosPruebaServidorHttp {

    private static final String BASE = "/protocolos";

    private ProtocolosPruebaServidorHttp() {
    }

    public static void registrar(HttpServer servidor, ProtocolosPruebaService servicio) {
        servidor.createContext(BASE, exchange -> {
            try {
                atender(exchange, servicio);
            } catch (SinPermisoException e) {
                HttpJson.error(exchange, 403, "SIN_PERMISO", e.getMessage());
            } catch (ProtocoloNoEncontradoException e) {
                HttpJson.error(exchange, 404, "PROTOCOLO_NO_ENCONTRADO", e.getMessage());
            } catch (TipoPruebaNoEncontradoException e) {
                HttpJson.error(exchange, 404, "TIPO_NO_ENCONTRADO", e.getMessage());
            } catch (DatosProtocoloInvalidosException | IllegalArgumentException
                    | JsonParseException e) {
                HttpJson.error(exchange, 400, "DATOS_INVALIDOS", e.getMessage());
            }
        });
    }

    private static void atender(HttpExchange exchange, ProtocolosPruebaService servicio)
            throws IOException, SinPermisoException, ProtocoloNoEncontradoException,
            TipoPruebaNoEncontradoException, DatosProtocoloInvalidosException {
        Usuario usuario = HttpJson.usuario(exchange);
        if (usuario == null) {
            throw new SinPermisoException("Falta la identidad del usuario");
        }
        String ruta = exchange.getRequestURI().getPath().substring(BASE.length());
        String metodo = exchange.getRequestMethod();

        if (metodo.equals("GET") && ruta.isEmpty()) {
            Long tipo = null;
            Boolean activo = null;
            String consulta = exchange.getRequestURI().getQuery();
            for (String par : consulta == null ? new String[0] : consulta.split("&")) {
                String[] p = par.split("=", 2);
                if (p[0].equals("tipoPruebaId")) {
                    tipo = Long.valueOf(p[1]);
                } else if (p[0].equals("activo")) {
                    activo = Boolean.valueOf(p[1]);
                }
            }
            HttpJson.responder(exchange, 200, servicio.listar(usuario, tipo, activo));
        } else if (metodo.equals("GET") && ruta.matches("/\\d+")) {
            HttpJson.responder(exchange, 200, servicio.consultar(usuario, id(ruta)));
        } else if (metodo.equals("POST") && ruta.isEmpty()) {
            HttpJson.responder(exchange, 201,
                    servicio.crear(usuario, HttpJson.leer(exchange, ProtocoloPrueba.class)));
        } else if (metodo.equals("PUT") && ruta.matches("/\\d+")) {
            HttpJson.responder(exchange, 200, servicio.modificar(
                    usuario, id(ruta), HttpJson.leer(exchange, ProtocoloPrueba.class)));
        } else if (metodo.equals("DELETE") && ruta.matches("/\\d+")) {
            servicio.desactivar(usuario, id(ruta));
            HttpJson.responder(exchange, 200, servicio.consultar(usuario, id(ruta)));
        } else {
            HttpJson.error(exchange, 404, "NO_ENCONTRADO", "Ruta desconocida");
        }
    }

    private static long id(String ruta) {
        return Long.parseLong(ruta.substring(1));
    }
}
