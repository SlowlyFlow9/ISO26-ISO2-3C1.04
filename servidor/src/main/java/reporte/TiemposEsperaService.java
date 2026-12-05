package reporte;

import java.time.LocalDate;

import paciente.DatosInvalidosException;
import paciente.SinPermisoException;
import paciente.Usuario;
import solicitud.Prioridad;

/** Servicio de consulta de los tiempos de espera (CU31, D-063). */
public interface TiemposEsperaService {

    InformeTiemposEspera generar(
            Usuario solicitante,
            LocalDate desde,
            LocalDate hasta,
            Long tipoPruebaId,
            Prioridad prioridad)
            throws SinPermisoException, DatosInvalidosException;
}
