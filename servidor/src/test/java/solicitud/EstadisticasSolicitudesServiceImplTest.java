package solicitud;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import paciente.DatosInvalidosException;
import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

class EstadisticasSolicitudesServiceImplTest {

    private SolicitudesRepositorioMemoria repositorio;
    private EstadisticasSolicitudesService servicio;

    private final Usuario medico =
            new Usuario("medico", Rol.MEDICO, 1L);

    @BeforeEach
    void preparar() {
        repositorio = new SolicitudesRepositorioMemoria();
        servicio = new EstadisticasSolicitudesServiceImpl(repositorio);
    }

    private void guardar(
            long medicoId,
            long tipoPruebaId,
            Prioridad prioridad,
            LocalDateTime fecha,
            EstadoSolicitud estado) {
        repositorio.guardar(new SolicitudPrueba(
                0, 10, medicoId, tipoPruebaId,
                "Indicación", "Justificación", prioridad, fecha, estado));
    }

    private <T> Map<T, Long> cantidades(
            java.util.List<EstadisticasSolicitudes.ConteoEstado> conteos,
            Function<EstadisticasSolicitudes.ConteoEstado, T> clave) {
        return conteos.stream().collect(Collectors.toMap(
                clave, EstadisticasSolicitudes.ConteoEstado::cantidad));
    }

    @Test
    void cuentaSoloSolicitudesPropiasPorEstadoTipoYPrioridad()
            throws Exception {
        guardar(1, 4, Prioridad.URGENTE,
                LocalDateTime.of(2026, 12, 2, 8, 0),
                EstadoSolicitud.PENDIENTE_CITACION);
        guardar(1, 4, Prioridad.URGENTE,
                LocalDateTime.of(2026, 12, 2, 9, 0),
                EstadoSolicitud.CITADA);
        guardar(1, 8, Prioridad.ORDINARIA,
                LocalDateTime.of(2026, 12, 2, 10, 0),
                EstadoSolicitud.REALIZADA);
        guardar(2, 4, Prioridad.PREFERENTE,
                LocalDateTime.of(2026, 12, 2, 11, 0),
                EstadoSolicitud.ANULADA);

        EstadisticasSolicitudes resultado =
                servicio.consultar(medico, null, null);

        assertEquals(3, resultado.totalSolicitudes());
        assertEquals(Map.of(
                EstadoSolicitud.PENDIENTE_CITACION, 1L,
                EstadoSolicitud.CITADA, 1L,
                EstadoSolicitud.REALIZADA, 1L),
                cantidades(resultado.porEstado(),
                        EstadisticasSolicitudes.ConteoEstado::estado));
        assertEquals(Map.of(4L, 2L, 8L, 1L),
                resultado.porTipoPrueba().stream().collect(
                        Collectors.toMap(
                                EstadisticasSolicitudes.ConteoTipoPrueba::tipoPruebaId,
                                EstadisticasSolicitudes.ConteoTipoPrueba::cantidad)));
        assertEquals(Map.of(
                Prioridad.URGENTE, 2L,
                Prioridad.ORDINARIA, 1L),
                resultado.porPrioridad().stream().collect(
                        Collectors.toMap(
                                EstadisticasSolicitudes.ConteoPrioridad::prioridad,
                                EstadisticasSolicitudes.ConteoPrioridad::cantidad)));
    }

    @Test
    void aplicaFiltroDeFechasIncluyendoAmbosLimites()
            throws Exception {
        guardar(1, 4, Prioridad.URGENTE,
                LocalDate.of(2026, 12, 1).atStartOfDay(),
                EstadoSolicitud.PENDIENTE_CITACION);
        guardar(1, 4, Prioridad.URGENTE,
                LocalDate.of(2026, 12, 3).atTime(23, 59),
                EstadoSolicitud.CITADA);
        guardar(1, 8, Prioridad.ORDINARIA,
                LocalDate.of(2026, 11, 30).atTime(23, 59),
                EstadoSolicitud.REALIZADA);
        guardar(1, 8, Prioridad.ORDINARIA,
                LocalDate.of(2026, 12, 4).atStartOfDay(),
                EstadoSolicitud.ANULADA);

        EstadisticasSolicitudes resultado = servicio.consultar(
                medico,
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2026, 12, 3));

        assertEquals(2, resultado.totalSolicitudes());
        assertEquals(2, resultado.porEstado().stream()
                .mapToLong(EstadisticasSolicitudes.ConteoEstado::cantidad)
                .sum());
    }

    @Test
    void deniegaRolNoMedicoYSolicitanteSinIdentificador()
            throws Exception {
        assertThrows(SinPermisoException.class, () ->
                servicio.consultar(
                        new Usuario("admin", Rol.ADMINISTRADOR, 1L),
                        null, null));
        assertThrows(SinPermisoException.class, () ->
                servicio.consultar(
                        new Usuario("medico", Rol.MEDICO),
                        null, null));
        assertThrows(SinPermisoException.class, () ->
                servicio.consultar(
                        new Usuario("medico", Rol.MEDICO, 0L),
                        null, null));
    }

    @Test
    void rechazaIntervaloParcialOInvertido() {
        assertThrows(DatosInvalidosException.class, () ->
                servicio.consultar(
                        medico, LocalDate.of(2026, 12, 1), null));
        assertThrows(DatosInvalidosException.class, () ->
                servicio.consultar(
                        medico,
                        LocalDate.of(2026, 12, 3),
                        LocalDate.of(2026, 12, 1)));
    }

    @Test
    void devuelveVacioSiNoHaySolicitudesPropias()
            throws Exception {
        EstadisticasSolicitudes resultado =
                servicio.consultar(medico, null, null);

        assertEquals(0, resultado.totalSolicitudes());
        assertEquals(0, resultado.porEstado().size());
        assertEquals(0, resultado.porTipoPrueba().size());
        assertEquals(0, resultado.porPrioridad().size());
    }
}
