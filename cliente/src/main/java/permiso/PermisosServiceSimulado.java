package permiso;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;

import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;
import rol.RolSistema;
import rol.RolesService;

/**
 * CU39 - Servicio de permisos en memoria para usar el cliente sin el servidor.
 * Aplica las reglas de D-066 y lanza las mismas excepciones que PermisosServiceHttp.
 * Los roles los obtiene del servicio de roles de CU38 que recibe.
 */
public class PermisosServiceSimulado implements PermisosService {

    //Catalogo fijo de permisos (D-066), en el orden en que se muestra
    static final List<Permiso> CATALOGO = List.of(
            new Permiso("CITAS_PROPIAS_CONSULTAR", "Consultar sus propias citas",
                    "El paciente consulta, confirma, cambia o cancela sus citas"),
            new Permiso("PACIENTES_GESTIONAR", "Gestionar pacientes",
                    "Dar de alta, modificar y dar de baja a pacientes"),
            new Permiso("CITAS_GESTIONAR", "Gestionar citas y agendas",
                    "Gestionar las citas de los pacientes, las agendas y los huecos"),
            new Permiso("PRIORIDADES_GESTIONAR", "Gestionar listas de espera y prioridades",
                    "Consultar las listas de espera y cambiar prioridades"),
            new Permiso("SOLICITUDES_PRESCRIBIR", "Prescribir y gestionar solicitudes",
                    "Prescribir pruebas diagnósticas y de seguimiento y gestionarlas"),
            new Permiso("PRUEBAS_REALIZAR", "Realizar pruebas e imágenes",
                    "Marcar pruebas como realizadas, registrar incidencias e imágenes"),
            new Permiso("INFORMES_CREAR", "Crear informes de paciente",
                    "Redactar el informe de una prueba realizada"),
            new Permiso("INFORMES_CONSULTAR", "Consultar informes de pacientes",
                    "Consultar los informes de un paciente"),
            new Permiso("CONFIGURACION_GESTIONAR", "Configurar el sistema",
                    "Tipos de prueba, protocolos, horarios, políticas y reglas de prioridad"),
            new Permiso("ROLES_PERMISOS_GESTIONAR", "Gestionar roles y permisos",
                    "Gestionar los roles del sistema y sus permisos"),
            new Permiso("AUDITORIA_CONSULTAR", "Consultar auditorías",
                    "Consultar las actividades de los usuarios y los accesos a datos clínicos"));

    //Permisos fijos de los cuatro roles basicos, equivalentes al control de D-016
    static final Map<String, List<String>> PERMISOS_BASICOS = Map.of(
            Rol.PACIENTE.name(), List.of("CITAS_PROPIAS_CONSULTAR"),
            Rol.MEDICO.name(), List.of("SOLICITUDES_PRESCRIBIR", "PRUEBAS_REALIZAR",
                    "INFORMES_CREAR", "INFORMES_CONSULTAR"),
            Rol.PERSONAL_ADMINISTRATIVO.name(), List.of("PACIENTES_GESTIONAR", "CITAS_GESTIONAR",
                    "PRIORIDADES_GESTIONAR"),
            Rol.ADMINISTRADOR.name(), List.of("CONFIGURACION_GESTIONAR", "ROLES_PERMISOS_GESTIONAR",
                    "AUDITORIA_CONSULTAR"));

    private final RolesService roles;
    private final Map<Long, List<String>> permisosPorRol = new HashMap<>();
    private final List<CambioPermisos> historial = new ArrayList<>();
    private long siguienteCambio = 1;

    public PermisosServiceSimulado(RolesService roles) {
        if (roles == null) {
            throw new IllegalArgumentException("El servicio de roles es obligatorio");
        }
        this.roles = roles;
    }

    /** Asigna permisos a un rol sin comprobaciones, para preparar datos de ejemplo o de prueba. */
    public synchronized PermisosServiceSimulado conPermisos(long rolId, List<String> permisos) {
        permisosPorRol.put(rolId, ordenados(permisos));
        return this;
    }

    @Override
    public List<Permiso> consultarCatalogo(Usuario solicitante) {
        comprobarPermiso(solicitante);
        return CATALOGO;
    }

    @Override
    public synchronized List<String> consultarPermisosDeRol(Usuario solicitante, long rolId) {
        comprobarPermiso(solicitante);
        return permisosDe(buscarRol(solicitante, rolId));
    }

    @Override
    public synchronized List<String> asignarPermisos(Usuario solicitante, long rolId, DatosPermisos datos) {
        comprobarPermiso(solicitante);
        RolSistema rol = buscarRol(solicitante, rolId);

        //Solo los roles personalizados y activos (D-066)
        if (!ValidadorPermisos.modificable(rol)) {
            throw new IllegalStateException("Los permisos de un rol básico o inactivo no se pueden modificar.");
        }

        //Permisos del catalogo y distintos de los actuales
        //Las listas inmutables lanzan una excepcion con contains(null), por eso se recorre la lista
        if (datos == null || datos.permisos() == null || datos.permisos().stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("Los permisos indicados no son válidos o no hay cambios.");
        }
        for (String codigo : datos.permisos()) {
            if (CATALOGO.stream().noneMatch(p -> p.codigo().equals(codigo))) {
                throw new IllegalArgumentException("Los permisos indicados no son válidos o no hay cambios.");
            }
        }
        List<String> anteriores = permisosDe(rol);
        List<String> nuevos = ordenados(datos.permisos());
        if (nuevos.equals(anteriores)) {
            throw new IllegalArgumentException("Los permisos indicados no son válidos o no hay cambios.");
        }

        //Se sustituye el conjunto completo y se guarda el cambio (D-017)
        permisosPorRol.put(rolId, nuevos);
        historial.add(new CambioPermisos(siguienteCambio++, rolId, anteriores, nuevos,
                solicitante.nombre(), LocalDateTime.now().withNano(0)));
        return nuevos;
    }

    @Override
    public synchronized List<CambioPermisos> consultarHistorial(Usuario solicitante, long rolId) {
        comprobarPermiso(solicitante);
        buscarRol(solicitante, rolId);
        List<CambioPermisos> cambios = new ArrayList<>();
        for (CambioPermisos cambio : historial) {
            if (cambio.rolId() == rolId) cambios.add(0, cambio);
        }
        return cambios;
    }

    // ---- Utilidades ----

    //Los roles basicos tienen sus permisos fijos; los personalizados, los asignados
    private List<String> permisosDe(RolSistema rol) {
        if (rol.basico()) {
            return PERMISOS_BASICOS.getOrDefault(rol.nombre(), List.of());
        }
        return permisosPorRol.getOrDefault(rol.id(), List.of());
    }

    private RolSistema buscarRol(Usuario solicitante, long rolId) {
        if (rolId <= 0) {
            throw new IllegalArgumentException("El identificador del rol no es válido.");
        }
        try {
            return roles.listar(solicitante).stream()
                    .filter(r -> r.id() == rolId)
                    .findFirst()
                    .orElseThrow(() -> new NoSuchElementException("No se ha encontrado el rol."));
        } catch (SinPermisoException e) {
            throw new SecurityException("No tienes permiso para gestionar permisos.", e);
        }
    }

    //Sin repetidos y en el orden del catalogo
    private static List<String> ordenados(List<String> codigos) {
        Set<String> unicos = new LinkedHashSet<>(codigos);
        List<String> resultado = new ArrayList<>();
        for (Permiso permiso : CATALOGO) {
            if (unicos.contains(permiso.codigo())) resultado.add(permiso.codigo());
        }
        return List.copyOf(resultado);
    }

    //Solo el administrador gestiona permisos (D-016)
    private static void comprobarPermiso(Usuario usuario) {
        if (usuario == null || usuario.rol() != Rol.ADMINISTRADOR) {
            throw new SecurityException("No tienes permiso para gestionar permisos.");
        }
    }
}
