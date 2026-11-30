package informe;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

import paciente.Rol;
import paciente.Usuario;

/**
 * CU15 - Servicio de informes en memoria para usar el cliente sin el servidor.
 * Aplica las reglas de D-049 y lanza las mismas excepciones que InformesServiceHttp.
 */
public class InformesServiceSimulado implements InformesService {

    //Orden de la lista: fecha de solicitud (la mas antigua primero) e id
    static final Comparator<SolicitudPendienteInforme> ORDEN =
            Comparator.comparing(SolicitudPendienteInforme::fechaSolicitud,
                            Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparingLong(SolicitudPendienteInforme::solicitudId);

    //Una solicitud guardada y si esta realizada
    private record Guardada(SolicitudPendienteInforme solicitud, boolean realizada) { }

    private final Map<Long, Guardada> solicitudes = new LinkedHashMap<>();
    private final Map<Long, InformePrueba> informesPorSolicitud = new LinkedHashMap<>();
    private long siguienteInforme = 1;

    public InformesServiceSimulado() { }

    /** Añade una solicitud; si no esta realizada simula una solicitud pendiente, citada o anulada. */
    public synchronized InformesServiceSimulado conSolicitud(SolicitudPendienteInforme solicitud,
            boolean realizada) {
        solicitudes.put(solicitud.solicitudId(), new Guardada(solicitud, realizada));
        return this;
    }

    //Datos de ejemplo para probar la pantalla sin servidor
    public static InformesServiceSimulado conDatosDeEjemplo() {
        LocalDateTime hoy = LocalDateTime.now().withNano(0);
        return new InformesServiceSimulado()
                .conSolicitud(new SolicitudPendienteInforme(1, 101, 1, hoy.minusDays(6)), true)
                .conSolicitud(new SolicitudPendienteInforme(2, 102, 2, hoy.minusDays(3)), true)
                .conSolicitud(new SolicitudPendienteInforme(3, 103, 1, hoy.minusDays(9)), true)
                .conSolicitud(new SolicitudPendienteInforme(4, 104, 3, hoy.minusDays(1)), false);
    }

    @Override
    public synchronized List<SolicitudPendienteInforme> consultarPendientes(Usuario solicitante) {
        comprobarPermiso(solicitante);
        return solicitudes.values().stream()
                .filter(Guardada::realizada)
                .map(Guardada::solicitud)
                .filter(s -> !informesPorSolicitud.containsKey(s.solicitudId()))
                .sorted(ORDEN)
                .toList();
    }

    @Override
    public synchronized InformePrueba crear(Usuario solicitante, DatosCreacionInforme datos) {
        comprobarPermiso(solicitante);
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

    //Solo el medico crea informes (D-016)
    private static void comprobarPermiso(Usuario usuario) {
        if (usuario == null || usuario.rol() != Rol.MEDICO) {
            throw new SecurityException("No tienes permiso para crear informes.");
        }
    }
}
