package reporte;

import java.time.LocalDate;

import paciente.DatosInvalidosException;
import paciente.SinPermisoException;
import paciente.Usuario;

/** Contrato del servicio de generación de reportes. */
public interface ReportesUsoService {

    ReporteUso generar(
            Usuario solicitante,
            LocalDate desde,
            LocalDate hasta)
            throws SinPermisoException,
            DatosInvalidosException;
}