package cita;

import java.util.List;
import java.util.Map;

import com.google.gson.reflect.TypeToken;

import paciente.ClienteJson;
import paciente.PacienteNoEncontradoException;
import paciente.ServicioNoDisponibleException;
import paciente.SinPermisoException;
import paciente.Usuario;
import solicitud.SolicitudPrueba;

/** CU25 - Gestión de citas contra el servidor (D-077). */
public class CitasAdministracionServiceHttp implements CitasAdministracionService {

    private static final String BASE = "/citas-administracion";

    private final ClienteJson cliente;

    public CitasAdministracionServiceHttp(String urlBase) {
        this.cliente = new ClienteJson(urlBase);
    }

    @Override
    public Cita asignar(Usuario solicitante, long solicitudId, long huecoId)
            throws SinPermisoException, SolicitudNoEncontradaException, SolicitudNoCitableException,
            PacienteNoEncontradoException, PacienteInactivoException, HuecoNoDisponibleException {
        var r = pedir(solicitante, "POST", "/citas",
                Map.of("solicitudId", solicitudId, "huecoId", huecoId));
        switch (r.codigo()) {
            case "SOLICITUD_NO_ENCONTRADA" -> throw new SolicitudNoEncontradaException(r.mensaje());
            case "SOLICITUD_NO_CITABLE" -> throw new SolicitudNoCitableException(r.mensaje());
            case "PACIENTE_NO_ENCONTRADO" -> throw new PacienteNoEncontradoException(r.mensaje());
            case "PACIENTE_INACTIVO" -> throw new PacienteInactivoException(r.mensaje());
            case "HUECO_NO_DISPONIBLE" -> throw new HuecoNoDisponibleException(r.mensaje());
            default -> {
                return correcta(r, Cita.class);
            }
        }
    }

    @Override
    public Cita reprogramar(Usuario solicitante, long citaId, long nuevoHuecoId)
            throws SinPermisoException, CitaNoEncontradaException, CitaNoModificableException,
            HuecoNoDisponibleException {
        var r = pedir(solicitante, "POST", "/citas/" + citaId + "/reprogramar",
                Map.of("huecoId", nuevoHuecoId));
        switch (r.codigo()) {
            case "CITA_NO_ENCONTRADA" -> throw new CitaNoEncontradaException(r.mensaje());
            case "CITA_NO_MODIFICABLE" -> throw new CitaNoModificableException(r.mensaje());
            case "HUECO_NO_DISPONIBLE" -> throw new HuecoNoDisponibleException(r.mensaje());
            default -> {
                return correcta(r, Cita.class);
            }
        }
    }

    @Override
    public Cita cancelar(Usuario solicitante, long citaId)
            throws SinPermisoException, CitaNoEncontradaException, CitaNoModificableException {
        var r = pedir(solicitante, "POST", "/citas/" + citaId + "/cancelar", null);
        switch (r.codigo()) {
            case "CITA_NO_ENCONTRADA" -> throw new CitaNoEncontradaException(r.mensaje());
            case "CITA_NO_MODIFICABLE" -> throw new CitaNoModificableException(r.mensaje());
            default -> {
                return correcta(r, Cita.class);
            }
        }
    }

    @Override
    public List<Cita> listarCitasDePaciente(Usuario solicitante, long pacienteId)
            throws SinPermisoException, PacienteNoEncontradoException {
        var r = pedir(solicitante, "GET", "/citas?pacienteId=" + pacienteId, null);
        if (r.codigo().equals("PACIENTE_NO_ENCONTRADO")) {
            throw new PacienteNoEncontradoException(r.mensaje());
        }
        return correcta(r, new TypeToken<List<Cita>>() { }.getType());
    }

    @Override
    public Cita consultarCita(Usuario solicitante, long citaId)
            throws SinPermisoException, CitaNoEncontradaException {
        var r = pedir(solicitante, "GET", "/citas/" + citaId, null);
        if (r.codigo().equals("CITA_NO_ENCONTRADA")) {
            throw new CitaNoEncontradaException(r.mensaje());
        }
        return correcta(r, Cita.class);
    }

    @Override
    public List<SolicitudPrueba> listarSolicitudesPendientes(Usuario solicitante, long pacienteId)
            throws SinPermisoException, PacienteNoEncontradoException {
        var r = pedir(solicitante, "GET", "/solicitudes?pacienteId=" + pacienteId, null);
        if (r.codigo().equals("PACIENTE_NO_ENCONTRADO")) {
            throw new PacienteNoEncontradoException(r.mensaje());
        }
        return correcta(r, new TypeToken<List<SolicitudPrueba>>() { }.getType());
    }

    @Override
    public List<HuecoDisponible> listarHuecosLibres(Usuario solicitante) throws SinPermisoException {
        return correcta(pedir(solicitante, "GET", "/huecos", null),
                new TypeToken<List<HuecoDisponible>>() { }.getType());
    }

    private ClienteJson.Respuesta pedir(Usuario solicitante, String metodo, String ruta, Object cuerpo)
            throws SinPermisoException {
        var r = cliente.enviar(solicitante, metodo, BASE + ruta, cuerpo);
        if (r.estado() == 403) {
            throw new SinPermisoException(r.mensaje());
        }
        return r;
    }

    private static <T> T correcta(ClienteJson.Respuesta r, java.lang.reflect.Type tipo) {
        if (!r.correcta()) {
            throw new ServicioNoDisponibleException(r.mensaje(), null);
        }
        return ClienteJson.leer(r, tipo);
    }
}
