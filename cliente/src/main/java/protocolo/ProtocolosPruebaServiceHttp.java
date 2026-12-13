package protocolo;

import java.util.List;

import com.google.gson.reflect.TypeToken;

import paciente.ClienteJson;
import paciente.ServicioNoDisponibleException;
import paciente.SinPermisoException;
import paciente.Usuario;

/** CU34 - Protocolos de prueba contra el servidor (D-077). */
public class ProtocolosPruebaServiceHttp implements ProtocolosPruebaService {

    private static final String BASE = "/protocolos";

    private final ClienteJson cliente;

    public ProtocolosPruebaServiceHttp(String urlBase) {
        this.cliente = new ClienteJson(urlBase);
    }

    @Override
    public ProtocoloPrueba crear(Usuario solicitante, ProtocoloPrueba datos)
            throws SinPermisoException, DatosProtocoloInvalidosException,
            TipoPruebaNoEncontradoException {
        var r = cliente.enviar(solicitante, "POST", BASE, datos);
        comprobarPermiso(r);
        comprobarDatos(r);
        if (r.codigo().equals("TIPO_NO_ENCONTRADO")) {
            throw new TipoPruebaNoEncontradoException(r.mensaje());
        }
        return correcta(r, ProtocoloPrueba.class);
    }

    @Override
    public ProtocoloPrueba consultar(Usuario solicitante, long id)
            throws ProtocoloNoEncontradoException {
        var r = cliente.enviar(solicitante, "GET", BASE + "/" + id, null);
        comprobarProtocolo(r);
        return correcta(r, ProtocoloPrueba.class);
    }

    @Override
    public List<ProtocoloPrueba> listar(Usuario solicitante, Long tipoPruebaId, Boolean activo) {
        StringBuilder ruta = new StringBuilder(BASE).append('?');
        if (tipoPruebaId != null) {
            ruta.append("tipoPruebaId=").append(tipoPruebaId).append('&');
        }
        if (activo != null) {
            ruta.append("activo=").append(activo);
        }
        return correcta(cliente.enviar(solicitante, "GET", ruta.toString(), null),
                new TypeToken<List<ProtocoloPrueba>>() { }.getType());
    }

    @Override
    public ProtocoloPrueba modificar(Usuario solicitante, long id, ProtocoloPrueba datos)
            throws SinPermisoException, DatosProtocoloInvalidosException,
            TipoPruebaNoEncontradoException, ProtocoloNoEncontradoException {
        var r = cliente.enviar(solicitante, "PUT", BASE + "/" + id, datos);
        comprobarPermiso(r);
        comprobarDatos(r);
        comprobarProtocolo(r);
        if (r.codigo().equals("TIPO_NO_ENCONTRADO")) {
            throw new TipoPruebaNoEncontradoException(r.mensaje());
        }
        return correcta(r, ProtocoloPrueba.class);
    }

    @Override
    public void desactivar(Usuario solicitante, long id)
            throws SinPermisoException, ProtocoloNoEncontradoException {
        var r = cliente.enviar(solicitante, "DELETE", BASE + "/" + id, null);
        comprobarPermiso(r);
        comprobarProtocolo(r);
        correcta(r, ProtocoloPrueba.class);
    }

    private static void comprobarPermiso(ClienteJson.Respuesta r) throws SinPermisoException {
        if (r.estado() == 403) {
            throw new SinPermisoException(r.mensaje());
        }
    }

    private static void comprobarDatos(ClienteJson.Respuesta r) throws DatosProtocoloInvalidosException {
        if (r.estado() == 400) {
            throw new DatosProtocoloInvalidosException(List.of(r.mensaje()));
        }
    }

    private static void comprobarProtocolo(ClienteJson.Respuesta r) throws ProtocoloNoEncontradoException {
        if (r.codigo().equals("PROTOCOLO_NO_ENCONTRADO")) {
            throw new ProtocoloNoEncontradoException(r.mensaje());
        }
    }

    private static <T> T correcta(ClienteJson.Respuesta r, java.lang.reflect.Type tipo) {
        if (!r.correcta()) {
            throw new ServicioNoDisponibleException(r.mensaje(), null);
        }
        return ClienteJson.leer(r, tipo);
    }
}
