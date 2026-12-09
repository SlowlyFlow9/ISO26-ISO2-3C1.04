package reporte;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import cita.Cita;
import cita.CitasRepositorio;
import cita.EstadoCita;
import paciente.ControlAcceso;
import paciente.DatosInvalidosException;
import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

/** Implementación del informe de cancelaciones (CU32). */

public class CancelacionesServiceImpl
        implements CancelacionesService {

    private final CitasRepositorio citas;

    public CancelacionesServiceImpl(CitasRepositorio citas) {
        this.citas = citas;
    }

    @Override
    public InformeCancelaciones generar(
            Usuario solicitante,
            LocalDate desde,
            LocalDate hasta)
            throws SinPermisoException,
            DatosInvalidosException {

        ControlAcceso.exigir(
                solicitante, Rol.PERSONAL_ADMINISTRATIVO);

        validarFechas(desde, hasta);

        Map<LocalDate, Long> cancelacionesPorDia =
                new TreeMap<>();

        long total = 0;

        for (Cita cita : citas.todas()) {

            if (cita.getEstado() != EstadoCita.CANCELADA
                    || cita.getFechaHora() == null) {
                continue;
            }

            LocalDate fecha = cita.getFechaHora()
                    .toLocalDate();

            if (!fecha.isBefore(desde)
                    && !fecha.isAfter(hasta)) {

                cancelacionesPorDia.merge(
                        fecha, 1L, Long::sum);

                total++;
            }
        }

        List<InformeCancelaciones.CancelacionesDia> detalle =
                cancelacionesPorDia.entrySet().stream()
                        .map(entrada ->
                                new InformeCancelaciones
                                        .CancelacionesDia(
                                        entrada.getKey().toString(),
                                        entrada.getValue()))
                        .toList();

        return new InformeCancelaciones(
                desde.toString(),
                hasta.toString(),
                total,
                detalle);
    }

    private void validarFechas(
            LocalDate desde,
            LocalDate hasta)
            throws DatosInvalidosException {

        if (desde == null || hasta == null) {
            throw new DatosInvalidosException(
                    List.of("Las dos fechas son obligatorias"));
        }

        if (desde.isAfter(hasta)) {
            throw new DatosInvalidosException(
                    List.of("La fecha inicial no puede ser "
                            + "posterior a la fecha final"));
        }
    }
}