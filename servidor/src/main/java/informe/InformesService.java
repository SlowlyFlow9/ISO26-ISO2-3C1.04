package informe;

import java.util.List;

import paciente.SinPermisoException;
import paciente.Usuario;

/**
 * CU15 y CU16 - Operaciones de los informes de pruebas (D-049, D-050 y D-051).
 * Solo las puede usar el rol Medico.
 *
 * Errores: SinPermisoException (sin rol Medico), IllegalArgumentException (datos o identificador
 * no validos), NoSuchElementException (solicitud, paciente o informe inexistente) y
 * SolicitudNoInformableException (solicitud no realizada o que ya tiene informe).
 */
public interface InformesService {

    //CU15: solicitudes realizadas que todavia no tienen informe, de la mas antigua a la mas reciente
    List<SolicitudPendienteInforme> consultarPendientes(
            Usuario solicitante) throws SinPermisoException;

    //CU15: crea el informe de una solicitud realizada y devuelve el informe guardado
    InformePrueba crear(
            Usuario solicitante,
            DatosCreacionInforme datos) throws SinPermisoException;

    //CU16: resumenes de los informes de un paciente, del mas reciente al mas antiguo
    List<ResumenInforme> listarPorPaciente(
            Usuario solicitante,
            long pacienteId) throws SinPermisoException;

    //CU16: informe completo con sus hallazgos, conclusion y recomendaciones
    InformePrueba consultar(
            Usuario solicitante,
            long informeId) throws SinPermisoException;
}
