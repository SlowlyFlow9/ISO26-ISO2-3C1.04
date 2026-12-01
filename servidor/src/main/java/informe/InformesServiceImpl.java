package informe;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.NoSuchElementException;

import paciente.ControlAcceso;
import paciente.PacientesRepositorio;
import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;
import solicitud.EstadoSolicitud;
import solicitud.SolicitudPrueba;
import solicitud.SolicitudesRepositorio;

/**
 * CU15 y CU16 - Implementacion de los informes de pruebas (D-049 y D-051).
 * Lee las solicitudes y los pacientes sin modificarlos: crear el informe no cambia el estado
 * de la solicitud.
 */
public class InformesServiceImpl implements InformesService {

    /** Longitud maxima de cada texto del informe (D-049). */
    public static final int MAXIMO_CARACTERES = 2000;

    //Orden de la lista: fecha de solicitud (la mas antigua primero) e id
    private static final Comparator<SolicitudPrueba> ORDEN =
            Comparator.comparing(SolicitudPrueba::getFechaSolicitud,
                            Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparingLong(SolicitudPrueba::getId);

    private final SolicitudesRepositorio solicitudes;
    private final InformesRepositorio informes;
    private final PacientesRepositorio pacientes;

    public InformesServiceImpl(
            SolicitudesRepositorio solicitudes,
            InformesRepositorio informes,
            PacientesRepositorio pacientes) {

        if (solicitudes == null || informes == null || pacientes == null) {
            throw new IllegalArgumentException("Los repositorios son obligatorios");
        }
        this.solicitudes = solicitudes;
        this.informes = informes;
        this.pacientes = pacientes;
    }

    @Override
    public List<SolicitudPendienteInforme> consultarPendientes(
            Usuario solicitante) throws SinPermisoException {

        ControlAcceso.exigir(solicitante, Rol.MEDICO);

        return solicitudes.todas().stream()
                .filter(s -> s.getEstado() == EstadoSolicitud.REALIZADA)
                .filter(s -> informes.buscarPorSolicitud(s.getId()).isEmpty())
                .sorted(ORDEN)
                .map(SolicitudPendienteInforme::de)
                .toList();
    }

    @Override
    public synchronized InformePrueba crear(
            Usuario solicitante,
            DatosCreacionInforme datos) throws SinPermisoException {

        //1. Comprobar el rol
        ControlAcceso.exigir(solicitante, Rol.MEDICO);

        //2. Datos obligatorios y longitud maxima
        if (datos == null || datos.solicitudId() == null) {
            throw new IllegalArgumentException("Falta la solicitud que se informa");
        }
        String hallazgos = obligatorio(datos.hallazgos(), "Los hallazgos son obligatorios");
        String conclusion = obligatorio(datos.conclusion(), "La conclusion es obligatoria");
        String recomendaciones = opcional(datos.recomendaciones());

        //3. La solicitud debe existir y estar realizada (CU19, D-040)
        SolicitudPrueba solicitud = solicitudes.buscarPorId(datos.solicitudId())
                .orElseThrow(() -> new NoSuchElementException("Solicitud no encontrada"));

        if (solicitud.getEstado() != EstadoSolicitud.REALIZADA) {
            throw new SolicitudNoInformableException("La solicitud no esta realizada");
        }

        //4. Cada solicitud tiene como maximo un informe
        if (informes.buscarPorSolicitud(solicitud.getId()).isPresent()) {
            throw new SolicitudNoInformableException("La solicitud ya tiene un informe");
        }

        //5. Guardar el informe con los datos de la solicitud, el usuario y la fecha (D-017)
        return informes.guardar(new InformePrueba(
                0,
                solicitud.getId(),
                solicitud.getPacienteId(),
                solicitud.getTipoPruebaId(),
                hallazgos,
                conclusion,
                recomendaciones,
                solicitante.nombre(),
                LocalDateTime.now()));
    }

    // ---- CU16 ----

    @Override
    public List<ResumenInforme> listarPorPaciente(
            Usuario solicitante,
            long pacienteId) throws SinPermisoException {

        //1. Comprobar el rol
        ControlAcceso.exigir(solicitante, Rol.MEDICO);

        //2. El paciente debe existir (CU22); si no tiene informes la lista esta vacia
        comprobarId(pacienteId);
        if (pacientes.buscarPorId(pacienteId).isEmpty()) {
            throw new NoSuchElementException("Paciente no encontrado");
        }

        //3. Del mas reciente al mas antiguo y sin los textos (D-051)
        return informes.listarPorPaciente(pacienteId).stream()
                .map(ResumenInforme::de)
                .toList();
    }

    @Override
    public InformePrueba consultar(
            Usuario solicitante,
            long informeId) throws SinPermisoException {

        ControlAcceso.exigir(solicitante, Rol.MEDICO);
        comprobarId(informeId);

        return informes.buscarPorId(informeId)
                .orElseThrow(() -> new NoSuchElementException("Informe no encontrado"));
    }

    //Los identificadores de paciente y de informe son positivos
    private static void comprobarId(long id) {
        if (id <= 0) {
            throw new IllegalArgumentException("El identificador debe ser positivo");
        }
    }

    //Texto obligatorio: no vacio y como maximo MAXIMO_CARACTERES sin contar los espacios de los extremos
    private static String obligatorio(String texto, String mensajeSiFalta) {
        if (texto == null || texto.isBlank()) {
            throw new IllegalArgumentException(mensajeSiFalta);
        }
        return comprobarLongitud(texto.trim());
    }

    //Texto opcional: vacio se guarda como null
    private static String opcional(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        return comprobarLongitud(texto.trim());
    }

    private static String comprobarLongitud(String texto) {
        if (texto.length() > MAXIMO_CARACTERES) {
            throw new IllegalArgumentException(
                    "Los textos del informe no pueden superar " + MAXIMO_CARACTERES + " caracteres");
        }
        return texto;
    }
}
