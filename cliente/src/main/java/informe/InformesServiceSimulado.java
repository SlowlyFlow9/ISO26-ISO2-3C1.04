package informe;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Set;

import paciente.Rol;
import paciente.Usuario;

/**
 * CU15 y CU16 - Servicio de informes en memoria para usar el cliente sin el servidor.
 * Aplica las reglas de D-049 y D-051 y lanza las mismas excepciones que InformesServiceHttp.
 */
public class InformesServiceSimulado implements InformesService {

    //CU15: orden de las pendientes: fecha de solicitud (la mas antigua primero) e id
    static final Comparator<SolicitudPendienteInforme> ORDEN =
            Comparator.comparing(SolicitudPendienteInforme::fechaSolicitud,
                            Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparingLong(SolicitudPendienteInforme::solicitudId);

    //CU16: orden de los informes: del mas reciente al mas antiguo; a igual fecha, el de mayor id primero
    static final Comparator<InformePrueba> MAS_RECIENTE_PRIMERO =
            Comparator.comparing(InformePrueba::fechaCreacion,
                            Comparator.nullsFirst(Comparator.<LocalDateTime>naturalOrder()))
                    .thenComparingLong(InformePrueba::id)
                    .reversed();

    //Una solicitud guardada y si esta realizada
    private record Guardada(SolicitudPendienteInforme solicitud, boolean realizada) { }

    private final Map<Long, Guardada> solicitudes = new LinkedHashMap<>();
    private final Map<Long, InformePrueba> informesPorSolicitud = new LinkedHashMap<>();
    private final Set<Long> pacientes = new HashSet<>();
    private long siguienteInforme = 1;

    public InformesServiceSimulado() { }

    /** Añade una solicitud; si no esta realizada simula una solicitud pendiente, citada o anulada. */
    public synchronized InformesServiceSimulado conSolicitud(SolicitudPendienteInforme solicitud,
            boolean realizada) {
        solicitudes.put(solicitud.solicitudId(), new Guardada(solicitud, realizada));
        pacientes.add(solicitud.pacienteId());
        return this;
    }

    /** CU16: añade un paciente que existe aunque no tenga solicitudes ni informes. */
    public synchronized InformesServiceSimulado conPaciente(long pacienteId) {
        pacientes.add(pacienteId);
        return this;
    }

    /** CU16: añade un informe ya creado (y su paciente). */
    public synchronized InformesServiceSimulado conInforme(InformePrueba informe) {
        informesPorSolicitud.put(informe.solicitudId(), informe);
        pacientes.add(informe.pacienteId());
        siguienteInforme = Math.max(siguienteInforme, informe.id() + 1);
        return this;
    }

    //Datos de ejemplo para probar las pantallas sin servidor
    public static InformesServiceSimulado conDatosDeEjemplo() {
        LocalDateTime hoy = LocalDateTime.now().withNano(0);
        return new InformesServiceSimulado()
                //CU15: pruebas realizadas pendientes de informe
                .conSolicitud(new SolicitudPendienteInforme(1, 101, 1, hoy.minusDays(6)), true)
                .conSolicitud(new SolicitudPendienteInforme(2, 102, 2, hoy.minusDays(3)), true)
                .conSolicitud(new SolicitudPendienteInforme(3, 103, 1, hoy.minusDays(9)), true)
                .conSolicitud(new SolicitudPendienteInforme(4, 104, 3, hoy.minusDays(1)), false)
                //CU16: pruebas ya informadas del paciente 101 y del 102
                .conSolicitud(new SolicitudPendienteInforme(5, 101, 1, hoy.minusDays(40)), true)
                .conSolicitud(new SolicitudPendienteInforme(6, 101, 2, hoy.minusDays(20)), true)
                .conSolicitud(new SolicitudPendienteInforme(7, 102, 3, hoy.minusDays(15)), true)
                .conInforme(new InformePrueba(1, 5, 101, 1, "Sin alteraciones óseas.",
                        "Radiografía normal.", null, "dra.garcia", hoy.minusDays(38)))
                .conInforme(new InformePrueba(2, 6, 101, 2, "Nódulo pulmonar de 4 mm en el lóbulo inferior derecho.",
                        "Hallazgo de baja sospecha.", "Control con TAC en 6 meses.", "dr.lopez", hoy.minusDays(18)))
                .conInforme(new InformePrueba(3, 7, 102, 3, "Engrosamiento de la mucosa del seno maxilar.",
                        "Sinusitis crónica.", null, "dr.lopez", hoy.minusDays(14)))
                .conPaciente(105);
    }

    // ---- CU15 ----

    @Override
    public synchronized List<SolicitudPendienteInforme> consultarPendientes(Usuario solicitante) {
        comprobarPermiso(solicitante, "No tienes permiso para crear informes.");
        return solicitudes.values().stream()
                .filter(Guardada::realizada)
                .map(Guardada::solicitud)
                .filter(s -> !informesPorSolicitud.containsKey(s.solicitudId()))
                .sorted(ORDEN)
                .toList();
    }

    @Override
    public synchronized InformePrueba crear(Usuario solicitante, DatosCreacionInforme datos) {
        comprobarPermiso(solicitante, "No tienes permiso para crear informes.");
        if (datos == null || !ValidadorInforme.validar(datos).isEmpty()) {
            throw new IllegalArgumentException("Los datos del informe no son válidos.");
        }

        Guardada guardada = solicitudes.get(datos.solicitudId());
        if (guardada == null) {
            throw new NoSuchElementException("No se ha encontrado la solicitud de prueba.");
        }
        if (!guardada.realizada() || informesPorSolicitud.containsKey(datos.solicitudId())) {
            throw new IllegalStateException("La prueba no está realizada o ya tiene un informe.");
        }

        //El paciente y el tipo de prueba se copian de la solicitud (D-049)
        SolicitudPendienteInforme solicitud = guardada.solicitud();
        String recomendaciones = datos.recomendaciones() == null || datos.recomendaciones().isBlank()
                ? null : datos.recomendaciones().trim();
        InformePrueba informe = new InformePrueba(siguienteInforme++, solicitud.solicitudId(),
                solicitud.pacienteId(), solicitud.tipoPruebaId(), datos.hallazgos().trim(),
                datos.conclusion().trim(), recomendaciones, solicitante.nombre(),
                LocalDateTime.now().withNano(0));
        informesPorSolicitud.put(solicitud.solicitudId(), informe);
        return informe;
    }

    // ---- CU16 ----

    @Override
    public synchronized List<ResumenInforme> listarPorPaciente(Usuario solicitante, long pacienteId) {
        comprobarPermiso(solicitante, "No tienes permiso para consultar informes.");
        comprobarId(pacienteId);
        if (!pacientes.contains(pacienteId)) {
            throw new NoSuchElementException("No se ha encontrado el paciente o el informe.");
        }
        return informesPorSolicitud.values().stream()
                .filter(i -> i.pacienteId() == pacienteId)
                .sorted(MAS_RECIENTE_PRIMERO)
                .map(i -> new ResumenInforme(i.id(), i.solicitudId(), i.tipoPruebaId(),
                        i.realizadoPor(), i.fechaCreacion()))
                .toList();
    }

    @Override
    public synchronized InformePrueba consultar(Usuario solicitante, long informeId) {
        comprobarPermiso(solicitante, "No tienes permiso para consultar informes.");
        comprobarId(informeId);
        return informesPorSolicitud.values().stream()
                .filter(i -> i.id() == informeId)
                .findFirst()
                .orElseThrow(() -> new NoSuchElementException("No se ha encontrado el paciente o el informe."));
    }

    // ---- Utilidades ----

    //Solo el medico crea y consulta informes (D-016)
    private static void comprobarPermiso(Usuario usuario, String mensaje) {
        if (usuario == null || usuario.rol() != Rol.MEDICO) {
            throw new SecurityException(mensaje);
        }
    }

    private static void comprobarId(long id) {
        if (id <= 0) {
            throw new IllegalArgumentException("El identificador no es válido.");
        }
    }
}
