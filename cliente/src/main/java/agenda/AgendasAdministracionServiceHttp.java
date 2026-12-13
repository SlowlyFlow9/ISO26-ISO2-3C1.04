package agenda;

import java.time.LocalDate;
import java.util.List;

import com.google.gson.reflect.TypeToken;

import paciente.ClienteJson;
import paciente.ServicioNoDisponibleException;
import paciente.SinPermisoException;
import paciente.Usuario;

/** CU26 - Agenda médica diaria contra el servidor (D-077). */
public class AgendasAdministracionServiceHttp implements AgendasService {

    private static final String BASE = "/agendas-medicas";

    private final ClienteJson cliente;

    public AgendasAdministracionServiceHttp(String urlBase) {
        this.cliente = new ClienteJson(urlBase);
    }

    @Override
    public AgendaMedica crear(Usuario solicitante, AgendaMedica datos)
            throws SinPermisoException, DatosAgendaInvalidosException {
        var r = pedir(solicitante, "POST", BASE, datos);
        comprobarDatos(r);
        return correcta(r, AgendaMedica.class);
    }

    @Override
    public AgendaMedica consultar(Usuario solicitante, long id)
            throws SinPermisoException, AgendaNoEncontradaException {
        var r = pedir(solicitante, "GET", BASE + "/" + id, null);
        comprobarExiste(r);
        return correcta(r, AgendaMedica.class);
    }

    @Override
    public List<AgendaMedica> listar(Usuario solicitante, Long medicoId, LocalDate fecha, Boolean activo)
            throws SinPermisoException {
        StringBuilder ruta = new StringBuilder(BASE).append('?');
        if (medicoId != null) {
            ruta.append("medicoId=").append(medicoId).append('&');
        }
        if (fecha != null) {
            ruta.append("fecha=").append(fecha).append('&');
        }
        if (activo != null) {
            ruta.append("activo=").append(activo);
        }
        return correcta(pedir(solicitante, "GET", ruta.toString(), null),
                new TypeToken<List<AgendaMedica>>() { }.getType());
    }

    @Override
    public AgendaMedica modificar(Usuario solicitante, long id, AgendaMedica datos)
            throws SinPermisoException, AgendaNoEncontradaException, DatosAgendaInvalidosException {
        var r = pedir(solicitante, "PUT", BASE + "/" + id, datos);
        comprobarDatos(r);
        comprobarExiste(r);
        return correcta(r, AgendaMedica.class);
    }

    @Override
    public void eliminar(Usuario solicitante, long id)
            throws SinPermisoException, AgendaNoEncontradaException {
        var r = pedir(solicitante, "DELETE", BASE + "/" + id, null);
        comprobarExiste(r);
        correcta(r, Boolean.class);
    }

    private ClienteJson.Respuesta pedir(Usuario solicitante, String metodo, String ruta, Object cuerpo)
            throws SinPermisoException {
        var r = cliente.enviar(solicitante, metodo, ruta, cuerpo);
        if (r.estado() == 403) {
            throw new SinPermisoException(r.mensaje());
        }
        return r;
    }

    private static void comprobarDatos(ClienteJson.Respuesta r) throws DatosAgendaInvalidosException {
        if (r.estado() == 400) {
            throw new DatosAgendaInvalidosException(List.of(r.mensaje()));
        }
    }

    private static void comprobarExiste(ClienteJson.Respuesta r) throws AgendaNoEncontradaException {
        if (r.estado() == 404) {
            throw new AgendaNoEncontradaException(r.mensaje());
        }
    }

    private static <T> T correcta(ClienteJson.Respuesta r, java.lang.reflect.Type tipo) {
        if (!r.correcta()) {
            throw new ServicioNoDisponibleException(r.mensaje(), null);
        }
        return ClienteJson.leer(r, tipo);
    }
}
