package reporte;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import paciente.SinPermisoException;
import paciente.Usuario;

/** Servicio con datos ficticios para probar la interfaz. */
public class ReportesUsoServiceSimulado
        implements ReportesUsoService {

    private final List<ActividadDiaria> actividad;

    public ReportesUsoServiceSimulado() {

        this(List.of(
                new ActividadDiaria(
                        LocalDate.now().minusDays(1).toString(),
                        5, 1, 2),
                new ActividadDiaria(
                        LocalDate.now().toString(),
                        3, 0, 1)));
    }

    public ReportesUsoServiceSimulado(
            List<ActividadDiaria> actividad) {

        this.actividad = List.copyOf(actividad);
    }

    @Override
    public ReporteUso generar(
            Usuario usuario,
            LocalDate desde,
            LocalDate hasta)
            throws SinPermisoException {

        ValidadorReporteUso.comprobarPermiso(usuario);
        ValidadorReporteUso.validarPeriodo(desde, hasta);

        List<ActividadDiaria> detalle =
                new ArrayList<>();

        long solicitudes = 0;
        long anulaciones = 0;
        long informes = 0;

        for (ActividadDiaria dia : actividad) {

            LocalDate fecha = LocalDate.parse(dia.fecha());

            if (fecha.isBefore(desde)
                    || fecha.isAfter(hasta)) {

                continue;
            }

            detalle.add(dia);

            solicitudes += dia.solicitudes();
            anulaciones += dia.anulaciones();
            informes += dia.informes();
        }

        detalle.sort(
                Comparator.comparing(ActividadDiaria::fecha));

        return new ReporteUso(
                desde.toString(),
                hasta.toString(),
                solicitudes,
                anulaciones,
                informes,
                detalle);
    }
}