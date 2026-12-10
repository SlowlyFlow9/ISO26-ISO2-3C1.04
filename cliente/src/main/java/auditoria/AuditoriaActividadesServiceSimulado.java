package auditoria;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import paciente.Rol;
import paciente.Usuario;

/**
 * CU40 - Servicio de auditoria de actividades en memoria para usar el cliente sin el servidor.
 * Aplica los filtros de D-067 y lanza las mismas excepciones que AuditoriaActividadesServiceHttp.
 */
public class AuditoriaActividadesServiceSimulado implements AuditoriaActividadesService {

    //De la mas reciente a la mas antigua; a igual fecha, la de mayor id primero
    static final Comparator<ActividadUsuario> MAS_RECIENTE_PRIMERO =
            Comparator.comparing(ActividadUsuario::fechaHora,
                            Comparator.nullsFirst(Comparator.<LocalDateTime>naturalOrder()))
                    .thenComparingLong(ActividadUsuario::id)
                    .reversed();

    private final List<ActividadUsuario> actividades = new ArrayList<>();

    public AuditoriaActividadesServiceSimulado() { }

    /** Añade una actividad al registro. */
    public synchronized AuditoriaActividadesServiceSimulado conActividad(ActividadUsuario actividad) {
        actividades.add(actividad);
        return this;
    }

    //Datos de ejemplo para probar la pantalla sin servidor
    public static AuditoriaActividadesServiceSimulado conDatosDeEjemplo() {
        LocalDateTime ahora = LocalDateTime.now().withNano(0);
        return new AuditoriaActividadesServiceSimulado()
                .conActividad(new ActividadUsuario(1, "lucia", "PERSONAL_ADMINISTRATIVO", ahora.minusDays(3),
                        OperacionActividad.ALTA, "/pacientes", null, ResultadoActividad.CORRECTA))
                .conActividad(new ActividadUsuario(2, "lucia", "PERSONAL_ADMINISTRATIVO", ahora.minusDays(2),
                        OperacionActividad.MODIFICACION, "/pacientes", 7L, ResultadoActividad.CORRECTA))
                .conActividad(new ActividadUsuario(3, "dr.lopez", "MEDICO", ahora.minusDays(1),
                        OperacionActividad.ALTA, "/informes", null, ResultadoActividad.CORRECTA))
                .conActividad(new ActividadUsuario(4, "dr.lopez", "MEDICO", ahora.minusHours(5),
                        OperacionActividad.BAJA, "/roles", 5L, ResultadoActividad.DENEGADA))
                .conActividad(new ActividadUsuario(5, "admin", "ADMINISTRADOR", ahora.minusHours(1),
                        OperacionActividad.MODIFICACION, "/permisos/roles", 5L, ResultadoActividad.CORRECTA));
    }

    @Override
    public synchronized List<ActividadUsuario> consultar(Usuario solicitante, FiltroActividades filtro) {
        if (solicitante == null || solicitante.rol() != Rol.ADMINISTRADOR) {
            throw new SecurityException("No tienes permiso para consultar la auditoría de actividades.");
        }
        FiltroActividades f = filtro == null ? FiltroActividades.sinFiltros() : filtro;
        if (f.desde() != null && f.hasta() != null && f.desde().isAfter(f.hasta())) {
            throw new IllegalArgumentException("Los filtros de la consulta no son válidos.");
        }
        return actividades.stream()
                .filter(a -> f.usuario() == null || f.usuario().equalsIgnoreCase(a.usuario()))
                .filter(a -> f.recurso() == null || f.recurso().equals(a.recurso()))
                .filter(a -> f.desde() == null
                        || (a.fechaHora() != null && !a.fechaHora().toLocalDate().isBefore(f.desde())))
                .filter(a -> f.hasta() == null
                        || (a.fechaHora() != null && !a.fechaHora().toLocalDate().isAfter(f.hasta())))
                .sorted(MAS_RECIENTE_PRIMERO)
                .toList();
    }
}
