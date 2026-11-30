package informe;

import java.util.List;

import paciente.Usuario;

/**
 * CU15 - Cliente. Operaciones de la creacion de informes que consume la interfaz (D-049 y D-050).
 * Solo las puede usar el rol Medico.
 *
 * Errores: IllegalArgumentException (datos no validos), SecurityException (sin permiso),
 * NoSuchElementException (solicitud inexistente), IllegalStateException (solicitud no realizada
 * o ya informada) y ServicioNoDisponibleException (fallo de comunicacion).
 */
public interface InformesService {

    //Solicitudes realizadas que todavia no tienen informe, de la mas antigua a la mas reciente
    List<SolicitudPendienteInforme> consultarPendientes(
            Usuario solicitante);

    //Crea el informe de una solicitud realizada y devuelve el informe guardado
    InformePrueba crear(
            Usuario solicitante,
            DatosCreacionInforme datos);
}
