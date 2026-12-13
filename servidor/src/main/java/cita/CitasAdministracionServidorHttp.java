package cita;

import java.io.IOException;

import com.google.gson.JsonParseException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import agenda.AgendaNoEncontradaException;
import agenda.HuecoAgendaNoEncontradoException;
import paciente.HttpJson;
import paciente.PacienteNoEncontradoException;
import paciente.SinPermisoException;
import paciente.Usuario;

/**
 * CU25 - Rutas HTTP de la gestión de citas por el personal administrativo (D-077).
 *
 * GET  /citas-administracion/solicitudes?pacienteId=n
 * GET  /citas-administracion/huecos
 * GET  /citas-administracion/citas?pacienteId=n
 * GET  /citas-administracion/citas/{id}
 * POST /citas-administracion/citas                    {"solicitudId": n, "huecoId": n}
 * POST /citas-administracion/citas/{id}/reprogramar   {"huecoId": n}
 * POST /citas-administracion/citas/{id}/cancelar
 */
public final class CitasAdministracionServidorHttp {

    private static final String BASE = "/citas-administracion";

    private record Peticion(long solicitudId, long huecoId) {
    }

    private CitasAdministracionServidorHttp() {
    }

    public static void registrar(HttpServer servidor, CitasAdministracionService servicio) {
        servidor.createContext(BASE, exchange -> {
            try {
                atender(exchange, servicio);
            } catch (SinPermisoException e) {
                HttpJson.error(exchange, 403, "SIN_PERMISO", e.getMessage());
            } catch (PacienteNoEncontradoException e) {
                HttpJson.error(exchange, 404, "PACIENTE_NO_ENCONTRADO", e.getMessage());
            } catch (SolicitudNoEncontradaException e) {
                HttpJson.error(exchange, 404, "SOLICITUD_NO_ENCONTRADA", e.getMessage());
            } catch (CitaNoEncontradaException e) {
                HttpJson.error(exchange, 404, "CITA_NO_ENCONTRADA", e.getMessage());
            } catch (SolicitudNoCitableException e) {
                HttpJson.error(exchange, 409, "SOLICITUD_NO_CITABLE", e.getMessage());
            } catch (PacienteInactivoException e) {
                HttpJson.error(exchange, 409, "PACIENTE_INACTIVO", e.getMessage());
            } catch (CitaNoModificableException e) {
                HttpJson.error(exchange, 409, "CITA_NO_MODIFICABLE", e.getMessage());
            } catch (HuecoNoDisponibleException | HuecoAgendaNoEncontradoException
                    | AgendaNoEncontradaException e) {
                HttpJson.error(exchange, 409, "HUECO_NO_DISPONIBLE", e.getMessage());
            } catch (IllegalArgumentException | JsonParseException e) {
                HttpJson.error(exchange, 400, "DATOS_INVALIDOS", e.getMessage());
            }
        });
    }

    private static void atender(HttpExchange exchange, CitasAdministracionService servicio)
            throws IOException, SinPermisoException, PacienteNoEncontradoException,
            SolicitudNoEncontradaException, SolicitudNoCitableException, PacienteInactivoException,
            CitaNoEncontradaException, CitaNoModificableException, HuecoNoDisponibleException,
            HuecoAgendaNoEncontradoException, AgendaNoEncontradaException {

        Usuario usuario = HttpJson.usuario(exchange);
        String ruta = exchange.getRequestURI().getPath().substring(BASE.length());
        String metodo = exchange.getRequestMethod();

        if (metodo.equals("GET") && ruta.equals("/huecos")) {
            HttpJson.responder(exchange, 200, servicio.listarHuecosLibres(usuario));
        } else if (metodo.equals("GET") && ruta.equals("/solicitudes")) {
            HttpJson.responder(exchange, 200,
                    servicio.listarSolicitudesPendientes(usuario, pacienteId(exchange)));
        } else if (metodo.equals("GET") && ruta.equals("/citas")) {
            HttpJson.responder(exchange, 200,
                    servicio.listarCitasDePaciente(usuario, pacienteId(exchange)));
        } else if (metodo.equals("GET") && ruta.matches("/citas/\\d+")) {
            HttpJson.responder(exchange, 200, servicio.consultarCita(usuario, id(ruta)));
        } else if (metodo.equals("POST") && ruta.equals("/citas")) {
            Peticion p = HttpJson.leer(exchange, Peticion.class);
            HttpJson.responder(exchange, 201, servicio.asignar(usuario, p.solicitudId(), p.huecoId()));
        } else if (metodo.equals("POST") && ruta.matches("/citas/\\d+/reprogramar")) {
            Peticion p = HttpJson.leer(exchange, Peticion.class);
            HttpJson.responder(exchange, 200, servicio.reprogramar(usuario, id(ruta), p.huecoId()));
        } else if (metodo.equals("POST") && ruta.matches("/citas/\\d+/cancelar")) {
            HttpJson.responder(exchange, 200, servicio.cancelar(usuario, id(ruta)));
        } else {
            HttpJson.error(exchange, 404, "NO_ENCONTRADO", "Ruta desconocida");
        }
    }

    private static long id(String ruta) {
        return Long.parseLong(ruta.split("/")[2]);
    }

    private static long pacienteId(HttpExchange exchange) {
        String consulta = exchange.getRequestURI().getQuery();
        if (consulta == null || !consulta.startsWith("pacienteId=")) {
            throw new IllegalArgumentException("Falta pacienteId");
        }
        return Long.parseLong(consulta.substring("pacienteId=".length()));
    }
}
