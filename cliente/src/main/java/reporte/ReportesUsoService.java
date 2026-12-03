package reporte;

import java.time.LocalDate;

import paciente.SinPermisoException;
import paciente.Usuario;

/** Contrato del servicio de reportes de uso. */
public interface ReportesUsoService {

    ReporteUso generar(
            Usuario usuario,
            LocalDate desde,
            LocalDate hasta)
            throws SinPermisoException;
}