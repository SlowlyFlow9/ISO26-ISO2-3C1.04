package auditoria;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import paciente.ControlAcceso;
import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

/**
 * CU40 - Implementacion de la auditoria de actividades (D-067).
 * Registra las modificaciones de todas las rutas; las consultas (GET) las audita CU41 (D-064).
 */
public class AuditoriaActividadesServiceImpl implements AuditoriaActividadesService {

    //De la mas reciente a la mas antigua; a igual fecha, la de mayor id primero
    private static final Comparator<ActividadUsuario> MAS_RECIENTE_PRIMERO =
            Comparator.comparing(ActividadUsuario::fechaHora)
                    .thenComparingLong(ActividadUsuario::id)
                    .reversed();

    private final ActividadesRepositorio repositorio;
    private final Clock reloj;

    public AuditoriaActividadesServiceImpl(ActividadesRepositorio repositorio) {
        this(repositorio, Clock.systemDefaultZone());
    }

    //El reloj se puede cambiar en las pruebas para fijar la fecha de las actividades
    AuditoriaActividadesServiceImpl(ActividadesRepositorio repositorio, Clock reloj) {
        if (repositorio == null || reloj == null) {
            throw new IllegalArgumentException("El repositorio y el reloj son obligatorios");
        }
        this.repositorio = repositorio;
        this.reloj = reloj;
    }

    @Override
    public Optional<ActividadUsuario> registrar(String usuario, String rol, String metodo, String ruta,
            int codigoRespuesta) {

        //1. Solo las operaciones que modifican datos y que terminan en 2xx o 403
        OperacionActividad operacion = OperacionActividad.desdeMetodo(metodo);
        ResultadoActividad resultado = ResultadoActividad.desdeCodigo(codigoRespuesta);
        if (operacion == null || resultado == null || ruta == null || ruta.isBlank()) {
            return Optional.empty();
        }

        //2. El recurso es la ruta sin los identificadores; el id, el primero que aparece
        return Optional.of(repositorio.guardar(new ActividadUsuario(
                0,
                normalizar(usuario, "desconocido"),
                normalizar(rol, "DESCONOCIDO"),
                LocalDateTime.now(reloj),
                operacion,
                recurso(ruta),
                recursoId(ruta),
                resultado)));
    }

    @Override
    public List<ActividadUsuario> consultar(Usuario solicitante, FiltroActividades filtro)
            throws SinPermisoException {

        ControlAcceso.exigir(solicitante, Rol.ADMINISTRADOR);

        FiltroActividades f = filtro == null ? FiltroActividades.sinFiltros() : filtro;
        if (f.desde() != null && f.hasta() != null && f.desde().isAfter(f.hasta())) {
            throw new IllegalArgumentException("La fecha desde no puede ser posterior a la fecha hasta");
        }

        return repositorio.todas().stream()
                .filter(a -> f.usuario() == null || f.usuario().isBlank()
                        || f.usuario().trim().equalsIgnoreCase(a.usuario()))
                .filter(a -> f.recurso() == null || f.recurso().isBlank() || f.recurso().trim().equals(a.recurso()))
                .filter(a -> f.desde() == null || !a.fechaHora().toLocalDate().isBefore(f.desde()))
                .filter(a -> f.hasta() == null || !a.fechaHora().toLocalDate().isAfter(f.hasta()))
                .sorted(MAS_RECIENTE_PRIMERO)
                .toList();
    }

    // ---- Utilidades ----

    /** Ruta sin los segmentos numericos: /citas/3/cancelar pasa a /citas/cancelar. */
    static String recurso(String ruta) {
        List<String> segmentos = new ArrayList<>();
        for (String segmento : ruta.split("/")) {
            if (!segmento.isEmpty() && !esNumero(segmento)) {
                segmentos.add(segmento);
            }
        }
        return "/" + String.join("/", segmentos);
    }

    /** Primer segmento numerico positivo de la ruta, o null si no tiene: /citas/3/cancelar da 3. */
    static Long recursoId(String ruta) {
        for (String segmento : ruta.split("/")) {
            if (esNumero(segmento)) {
                try {
                    long id = Long.parseLong(segmento);
                    if (id > 0) {
                        return id;
                    }
                } catch (NumberFormatException e) {
                    //Un numero demasiado grande no es un id
                }
            }
        }
        return null;
    }

    private static boolean esNumero(String segmento) {
        return !segmento.isEmpty() && segmento.chars().allMatch(Character::isDigit);
    }

    private static String normalizar(String valor, String valorDesconocido) {
        return valor == null || valor.isBlank() ? valorDesconocido : valor.trim();
    }
}
