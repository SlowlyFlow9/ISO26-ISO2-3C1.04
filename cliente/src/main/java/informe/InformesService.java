package informe;

import java.util.List;

import paciente.Usuario;

/**
 * CU15 y CU16 - Cliente. Operaciones de los informes que consume la interfaz (D-049, D-050 y D-051).
 * Solo las puede usar el rol Medico.
 *
 * Errores: IllegalArgumentException (datos o identificador no validos), SecurityException (sin permiso),
 * NoSuchElementException (solicitud, paciente o informe inexistente), IllegalStateException (solicitud
 * no realizada o ya informada) y ServicioNoDisponibleException (fallo de comunicacion).
 */
public interface InformesService {

    //CU15: solicitudes realizadas que todavia no tienen informe, de la mas antigua a la mas reciente
    List<SolicitudPendienteInforme> consultarPendientes(
            Usuario solicitante);

    //CU15: crea el informe de una solicitud realizada y devuelve el informe guardado
    InformePrueba crear(
            Usuario solicitante,
            DatosCreacionInforme datos);

    //CU16: resumenes de los informes de un paciente, del mas reciente al mas antiguo
    List<ResumenInforme> listarPorPaciente(
            Usuario solicitante,
            long pacienteId);

    //CU16: informe completo con sus hallazgos, conclusion y recomendaciones
    InformePrueba consultar(
            Usuario solicitante,
            long informeId);
}
