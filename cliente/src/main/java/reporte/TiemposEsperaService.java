package reporte;

import java.time.LocalDate;

import paciente.SinPermisoException;
import paciente.Usuario;
import solicitud.Prioridad;

/** Contrato cliente para consultar informes de tiempos de espera (CU31). */
public interface TiemposEsperaService {

    InformeTiemposEspera consultar(
            Usuario usuario,
            LocalDate desde,
            LocalDate hasta,
            Long tipoPruebaId,
            Prioridad prioridad)
            throws SinPermisoException;
}
