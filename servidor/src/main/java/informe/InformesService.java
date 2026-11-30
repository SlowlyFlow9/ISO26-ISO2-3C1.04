package informe;

import java.util.List;

import paciente.SinPermisoException;
import paciente.Usuario;

/**
 * CU15 - Operaciones de la creacion de informes (D-049 y D-050). Solo las puede usar el rol Medico.
 *
 * Errores: SinPermisoException (sin rol Medico), IllegalArgumentException (datos no validos),
 * NoSuchElementException (solicitud inexistente) y SolicitudNoInformableException
 * (solicitud no realizada o que ya tiene informe).
 */
public interface InformesService {

    //Solicitudes realizadas que todavia no tienen informe, de la mas antigua a la mas reciente
    List<SolicitudPendienteInforme> consultarPendientes(
            Usuario solicitante) throws SinPermisoException;

    //Crea el informe de una solicitud realizada y devuelve el informe guardado
    InformePrueba crear(
            Usuario solicitante,
            DatosCreacionInforme datos) throws SinPermisoException;
}
