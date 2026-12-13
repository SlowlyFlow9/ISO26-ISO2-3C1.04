package tipoprueba;

import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;

import com.google.gson.JsonParseException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import paciente.HttpJson;
import paciente.Usuario;

/**
 * CU33 - Rutas HTTP de los tipos de prueba (D-077).
 *
 * GET    /tipos-prueba?estado=TODOS&texto=...
 * GET    /tipos-prueba/{id}
 * GET    /tipos-prueba/{id}/pendientes
 * POST   /tipos-prueba
 * PUT    /tipos-prueba/{id}
 * DELETE /tipos-prueba/{id}?confirmado=true
 */
public final class TiposPruebaServidorHttp {

    private static final String BASE = "/tipos-prueba";

    private TiposPruebaServidorHttp() {
    }

    public static void registrar(HttpServer servidor, RepositorioTiposPrueba repositorio,
            ConsultaPruebasPendientes pendientes, RegistroAuditoria auditoria) {
        servidor.createContext(BASE, exchange -> {
            Usuario usuario = HttpJson.usuario(exchange);
            if (usuario == null) {
                HttpJson.error(exchange, 403, "SIN_PERMISO", "Falta la identidad del usuario");
                return;
            }
            // El servicio lleva el usuario dentro, así que se crea uno por petición.
            TiposPruebaService servicio = new TiposPruebaServiceImpl(
                    repositorio, new SesionSimple(usuario.nombre(), rol(usuario)), pendientes, auditoria);
            try {
                synchronized (repositorio) {
                    atender(exchange, servicio);
                }
            } catch (PermisoDenegadoException e) {
                HttpJson.error(exchange, 403, "SIN_PERMISO", e.getMessage());
            } catch (TipoPruebaNoEncontradoException e) {
                HttpJson.error(exchange, 404, "NO_ENCONTRADO", e.getMessage());
            } catch (NombreDuplicadoException e) {
                HttpJson.error(exchange, 409, "NOMBRE_DUPLICADO", e.getMessage());
            } catch (PruebasPendientesException e) {
                HttpJson.error(exchange, 409, "PRUEBAS_PENDIENTES", e.getMessage());
            } catch (ServicioException | IllegalArgumentException | JsonParseException e) {
                HttpJson.error(exchange, 400, "DATOS_INVALIDOS", e.getMessage());
            }
        });
    }

    private static Rol rol(Usuario usuario) {
        return switch (usuario.rol()) {
            case ADMINISTRADOR -> Rol.ADMINISTRADOR;
            case MEDICO -> Rol.MEDICO;
            case PACIENTE -> Rol.PACIENTE;
            default -> Rol.ADMISION;
        };
    }

    private static void atender(HttpExchange exchange, TiposPruebaService servicio)
            throws IOException, ServicioException {
        String ruta = exchange.getRequestURI().getPath().substring(BASE.length());
        String metodo = exchange.getRequestMethod();

        if (metodo.equals("GET") && ruta.isEmpty()) {
            HttpJson.responder(exchange, 200, servicio.listar(filtro(exchange)));
        } else if (metodo.equals("GET") && ruta.matches("/\\d+")) {
            HttpJson.responder(exchange, 200, servicio.consultar(id(ruta)));
        } else if (metodo.equals("GET") && ruta.matches("/\\d+/pendientes")) {
            HttpJson.responder(exchange, 200, servicio.contarPruebasPendientes(id(ruta)));
        } else if (metodo.equals("POST") && ruta.isEmpty()) {
            HttpJson.responder(exchange, 201,
                    servicio.crear(HttpJson.leer(exchange, DatosTipoPrueba.class)));
        } else if (metodo.equals("PUT") && ruta.matches("/\\d+")) {
            HttpJson.responder(exchange, 200,
                    servicio.modificar(id(ruta), HttpJson.leer(exchange, DatosTipoPrueba.class)));
        } else if (metodo.equals("DELETE") && ruta.matches("/\\d+")) {
            servicio.desactivar(id(ruta),
                    "confirmado=true".equals(exchange.getRequestURI().getQuery()));
            HttpJson.responder(exchange, 200, servicio.consultar(id(ruta)));
        } else {
            HttpJson.error(exchange, 404, "NO_ENCONTRADO", "Ruta desconocida");
        }
    }

    private static long id(String ruta) {
        return Long.parseLong(ruta.split("/")[1]);
    }

    private static FiltroTipoPrueba filtro(HttpExchange exchange) {
        String texto = "";
        FiltroTipoPrueba.Estado estado = FiltroTipoPrueba.Estado.TODOS;
        String consulta = exchange.getRequestURI().getRawQuery();
        for (String par : consulta == null ? new String[0] : consulta.split("&")) {
            String[] p = par.split("=", 2);
            String valor = p.length > 1 ? URLDecoder.decode(p[1], StandardCharsets.UTF_8) : "";
            if (p[0].equals("texto")) {
                texto = valor;
            } else if (p[0].equals("estado")) {
                estado = FiltroTipoPrueba.Estado.valueOf(valor);
            }
        }
        return new FiltroTipoPrueba(texto, estado);
    }
}
