package tipoprueba;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

import com.google.gson.reflect.TypeToken;

import paciente.ClienteJson;
import paciente.ServicioNoDisponibleException;
import paciente.Usuario;

/** CU33 - Tipos de prueba contra el servidor (D-077). */
public class TiposPruebaServiceHttp implements TiposPruebaService {

    private static final String BASE = "/tipos-prueba";

    private final ClienteJson cliente;
    private final Usuario usuario;

    public TiposPruebaServiceHttp(String urlBase, Usuario usuario) {
        this.cliente = new ClienteJson(urlBase);
        this.usuario = usuario;
    }

    @Override
    public TipoPrueba crear(DatosTipoPrueba datos) throws ServicioException {
        return pedir("POST", BASE, datos, TipoPrueba.class);
    }

    @Override
    public TipoPrueba consultar(long id) throws ServicioException {
        return pedir("GET", BASE + "/" + id, null, TipoPrueba.class);
    }

    @Override
    public List<TipoPrueba> listar(FiltroTipoPrueba filtro) throws ServicioException {
        String ruta = filtro == null ? BASE : BASE + "?estado=" + filtro.getEstado()
                + "&texto=" + URLEncoder.encode(filtro.getTexto(), StandardCharsets.UTF_8);
        return pedir("GET", ruta, null, new TypeToken<List<TipoPrueba>>() { }.getType());
    }

    @Override
    public TipoPrueba modificar(long id, DatosTipoPrueba datos) throws ServicioException {
        return pedir("PUT", BASE + "/" + id, datos, TipoPrueba.class);
    }

    // La pantalla avisa de las pruebas pendientes y pide confirmación antes de llamar aquí.
    @Override
    public void desactivar(long id) throws ServicioException {
        pedir("DELETE", BASE + "/" + id + "?confirmado=true", null, TipoPrueba.class);
    }

    @Override
    public int contarPruebasPendientes(long id) throws ServicioException {
        return pedir("GET", BASE + "/" + id + "/pendientes", null, Integer.class);
    }

    private <T> T pedir(String metodo, String ruta, Object cuerpo, java.lang.reflect.Type tipo)
            throws ServicioException {
        try {
            var r = cliente.enviar(usuario, metodo, ruta, cuerpo);
            if (r.codigo().equals("NOMBRE_DUPLICADO")) {
                throw new NombreDuplicadoException(r.mensaje());
            }
            if (!r.correcta()) {
                throw new ServicioException(r.mensaje());
            }
            return ClienteJson.leer(r, tipo);
        } catch (ServicioNoDisponibleException e) {
            throw new ServicioException(e.getMessage());
        }
    }
}
