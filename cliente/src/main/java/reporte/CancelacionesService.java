package reporte;

import java.time.LocalDate;

import paciente.SinPermisoException;
import paciente.Usuario;

/** Contrato del cliente para generar informes de cancelaciones (CU32) */
public interface CancelacionesService {

    InformeCancelaciones generar(
            Usuario usuario,
            LocalDate desde,
            LocalDate hasta)
            throws SinPermisoException;
}