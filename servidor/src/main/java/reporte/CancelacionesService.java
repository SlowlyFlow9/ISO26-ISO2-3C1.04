package reporte;

import java.time.LocalDate;

import paciente.DatosInvalidosException;
import paciente.SinPermisoException;
import paciente.Usuario;

/** Servicio de informes de cancelaciones de citas (CU32). */

public interface CancelacionesService {

    InformeCancelaciones generar(
            Usuario solicitante,
            LocalDate desde,
            LocalDate hasta)
            throws SinPermisoException,
            DatosInvalidosException;
}