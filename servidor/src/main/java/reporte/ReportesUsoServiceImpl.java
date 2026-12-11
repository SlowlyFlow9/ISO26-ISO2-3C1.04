package reporte;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import informe.InformesRepositorio;

import paciente.ControlAcceso;
import paciente.DatosInvalidosException;
import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

import solicitud.SolicitudPrueba;
import solicitud.SolicitudesRepositorio;

/** CU44: generación de reportes de uso (D-055). */
public class ReportesUsoServiceImpl
        implements ReportesUsoService {

    private final SolicitudesRepositorio solicitudes;
    private final InformesRepositorio informes;

    public ReportesUsoServiceImpl(
            SolicitudesRepositorio solicitudes,
            InformesRepositorio informes) {

        this.solicitudes = solicitudes;
        this.informes = informes;
    }

    @Override
    public ReporteUso generar(
            Usuario solicitante,
            LocalDate desde,
            LocalDate hasta)
            throws SinPermisoException,
            DatosInvalidosException {

        ControlAcceso.exigir(
                solicitante, Rol.ADMINISTRADOR);

        validarFechas(desde, hasta);

        // TreeMap mantiene las fechas ordenadas.
        Map<LocalDate, long[]> actividad =
                new TreeMap<>();

        // Posiciones:
        // 0: solicitudes, 1: anulaciones, 2: informes.
        for (SolicitudPrueba solicitud : solicitudes.todas()) {

            registrar(
                    actividad,
                    solicitud.getFechaSolicitud(),
                    desde, hasta, 0);

            registrar(
                    actividad,
                    solicitud.getFechaAnulacion(),
                    desde, hasta, 1);

            // Cada solicitud tiene como máximo un informe.
            informes.buscarPorSolicitud(solicitud.getId())
                    .ifPresent(informe ->
                            registrar(
                                    actividad,
                                    informe.fechaCreacion(),
                                    desde, hasta, 2));
        }

        long totalSolicitudes = 0;
        long totalAnulaciones = 0;
        long totalInformes = 0;

        List<ActividadDiaria> detalle =
                new ArrayList<>();

        for (var entrada : actividad.entrySet()) {

            long[] cantidades = entrada.getValue();

            totalSolicitudes += cantidades[0];
            totalAnulaciones += cantidades[1];
            totalInformes += cantidades[2];

            detalle.add(new ActividadDiaria(
                    entrada.getKey().toString(),
                    cantidades[0],
                    cantidades[1],
                    cantidades[2]));
        }

        return new ReporteUso(
                desde.toString(),
                hasta.toString(),
                totalSolicitudes,
                totalAnulaciones,
                totalInformes,
                detalle);
    }

    private static void validarFechas(
            LocalDate desde, LocalDate hasta)
            throws DatosInvalidosException {

        if (desde == null || hasta == null) {

            throw new DatosInvalidosException(
                    List.of("Las dos fechas son obligatorias"));
        }

        if (desde.isAfter(hasta)) {

            throw new DatosInvalidosException(
                    List.of("La fecha inicial no puede ser posterior a la final"));
        }
    }

    private static void registrar(
            Map<LocalDate, long[]> actividad,
            LocalDateTime fechaHora,
            LocalDate desde,
            LocalDate hasta,
            int tipo) {

        if (fechaHora == null) {
            return;
        }

        LocalDate fecha = fechaHora.toLocalDate();

        if (fecha.isBefore(desde) || fecha.isAfter(hasta)) {
            return;
        }

        long[] cantidades = actividad.computeIfAbsent(
                fecha, clave -> new long[3]);

        cantidades[tipo]++;
    }
}