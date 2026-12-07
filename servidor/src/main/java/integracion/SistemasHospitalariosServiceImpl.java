package integracion;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

import paciente.ControlAcceso;
import paciente.DatosInvalidosException;
import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

/** Reglas de negocio del catálogo de sistemas hospitalarios (CU42). */
public class SistemasHospitalariosServiceImpl
        implements SistemasHospitalariosService {

    private final SistemasHospitalariosRepositorio repositorio;

    public SistemasHospitalariosServiceImpl(
            SistemasHospitalariosRepositorio repositorio) {
        if (repositorio == null) {
            throw new IllegalArgumentException(
                    "El repositorio es obligatorio");
        }
        this.repositorio = repositorio;
    }

    @Override
    public List<SistemaHospitalario> listar(Usuario solicitante)
            throws SinPermisoException {
        exigirAdministrador(solicitante);
        return List.copyOf(repositorio.todos());
    }

    @Override
    public synchronized SistemaHospitalario crear(
            Usuario solicitante,
            DatosSistemaHospitalario datos)
            throws SinPermisoException, DatosInvalidosException {
        exigirAdministrador(solicitante);
        validar(datos);

        return repositorio.guardar(new SistemaHospitalario(
                0,
                datos.nombre().trim(),
                datos.tipo().trim(),
                normalizarUrl(datos.url()),
                true));
    }

    @Override
    public synchronized SistemaHospitalario modificar(
            Usuario solicitante,
            long id,
            DatosSistemaHospitalario datos)
            throws SinPermisoException, DatosInvalidosException,
            SistemaHospitalarioNoEncontradoException {
        exigirAdministrador(solicitante);
        validar(datos);

        SistemaHospitalario actual = repositorio.buscarPorId(id)
                .orElseThrow(() ->
                        new SistemaHospitalarioNoEncontradoException(
                                "No existe el sistema hospitalario con id "
                                        + id));

        return repositorio.guardar(new SistemaHospitalario(
                actual.id(),
                datos.nombre().trim(),
                datos.tipo().trim(),
                normalizarUrl(datos.url()),
                datos.activo()));
    }

    private static void exigirAdministrador(Usuario solicitante)
            throws SinPermisoException {
        ControlAcceso.exigir(solicitante, Rol.ADMINISTRADOR);
    }

    private static void validar(DatosSistemaHospitalario datos)
            throws DatosInvalidosException {
        List<String> errores = new ArrayList<>();

        if (datos == null) {
            errores.add("Los datos son obligatorios");
        } else {
            if (vacio(datos.nombre())) {
                errores.add("El nombre es obligatorio");
            }
            if (vacio(datos.tipo())) {
                errores.add("El tipo es obligatorio");
            }
            if (vacio(datos.url())) {
                errores.add("La URL es obligatoria");
            } else if (!urlValida(datos.url())) {
                errores.add(
                        "La URL debe ser absoluta, usar HTTP o HTTPS "
                        + "y no incluir credenciales, consulta ni fragmento");
            }
        }

        if (!errores.isEmpty()) {
            throw new DatosInvalidosException(errores);
        }
    }

    private static boolean urlValida(String texto) {
        try {
            URI uri = URI.create(texto.trim());
            String esquema = uri.getScheme();
            return uri.isAbsolute()
                    && esquema != null
                    && (esquema.equalsIgnoreCase("http")
                            || esquema.equalsIgnoreCase("https"))
                    && uri.getHost() != null
                    && uri.getUserInfo() == null
                    && uri.getQuery() == null
                    && uri.getFragment() == null;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static String normalizarUrl(String url) {
        return url.trim();
    }

    private static boolean vacio(String texto) {
        return texto == null || texto.isBlank();
    }
}
