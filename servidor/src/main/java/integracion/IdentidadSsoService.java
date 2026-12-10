package integracion;

import java.util.Comparator;

import paciente.SinPermisoException;
import paciente.Usuario;

/** Validación de la identidad operativa a través del Sistema SSO (CU45). */
public class IdentidadSsoService {

    // Caracteres de un token Bearer (RFC 6750). Evita inyectar cabeceras.
    private static final String TOKEN_VALIDO = "[A-Za-z0-9._~+/=-]{1,4096}";

    private final SistemasHospitalariosRepositorio sistemas;
    private final SsoClienteHttp clienteSso;

    public IdentidadSsoService(
            SistemasHospitalariosRepositorio sistemas,
            SsoClienteHttp clienteSso) {
        this.sistemas = sistemas;
        this.clienteSso = clienteSso;
    }

    /** Cualquier rol, y solo sobre su propia identidad. */
    public IdentidadValidada validar(Usuario usuario, String token)
            throws SinPermisoException, SsoException {

        if (usuario == null) {
            throw new SinPermisoException("Hay que indicar el usuario y el rol");
        }

        if (token == null || !token.matches(TOKEN_VALIDO)) {
            throw new SsoException(400, "Falta el token o no es válido");
        }

        SistemaHospitalario sso = sistemas.todos().stream()
                .filter(s -> s.activo() && "SSO".equalsIgnoreCase(s.tipo()))
                .min(Comparator.comparingLong(SistemaHospitalario::id))
                .orElseThrow(() -> new SsoException(503,
                        "No hay ningún SSO activo configurado"));

        SsoClienteHttp.Identidad identidad = clienteSso.consultar(sso, token);

        if (!usuario.nombre().equals(identidad.usuario())
                || !usuario.rol().name().equals(identidad.rol())) {
            throw new SinPermisoException(
                    "La identidad del SSO no coincide con la declarada");
        }

        return new IdentidadValidada(usuario.nombre(), usuario.rol(), sso.id());
    }
}
