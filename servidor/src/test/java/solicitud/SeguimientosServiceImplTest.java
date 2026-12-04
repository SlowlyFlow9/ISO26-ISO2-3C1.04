package solicitud;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import cita.CitasRepositorioMemoria;
import cita.IdentidadPacienteMemoria;
import cita.ServiciosCitasPrueba;
import cita.PacienteNoVinculadoException;
import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

/**
 * CU09: Pruebas del servicio de seguimientos del paciente.
 */
class SeguimientosServiceImplTest {

    private static final Usuario PACIENTE = new Usuario("paciente1", Rol.PACIENTE);

    private SolicitudesRepositorioMemoria repositorio;
    private SeguimientosServiceImpl servicio;

    @BeforeEach
    void preparar() {

        repositorio = new SolicitudesRepositorioMemoria();
        IdentidadPacienteMemoria identidad = new IdentidadPacienteMemoria();
        identidad.vincular("paciente1", 10L);

        servicio = new SeguimientosServiceImpl(repositorio, identidad,
                ServiciosCitasPrueba.citas(new CitasRepositorioMemoria(), identidad));
    }

    static SolicitudPrueba guardar(SolicitudesRepositorio repositorio, long pacienteId,
            boolean seguimiento, EstadoSolicitud estado, LocalDateTime fecha) {

        return repositorio.guardar(seguimiento
                ? new SolicitudPrueba(0, pacienteId, 20L, 30L, "Control", "Revision",
                        Prioridad.ORDINARIA, fecha, estado, 3, UnidadPeriodicidad.MESES, 4, null)
                : new SolicitudPrueba(0, pacienteId, 20L, 30L, "Control", "Revision",
                        Prioridad.ORDINARIA, fecha, estado));
    }

    private SolicitudPrueba guardar(long pacienteId, boolean seguimiento,
            EstadoSolicitud estado, LocalDateTime fecha) {
        return guardar(repositorio, pacienteId, seguimiento, estado, fecha);
    }

    @Test
    void devuelveSoloSeguimientosNoAnuladosDelPaciente() throws Exception {

        LocalDateTime fecha = LocalDateTime.of(2026, 11, 1, 9, 0);

        SolicitudPrueba pendiente = guardar(10L, true, EstadoSolicitud.PENDIENTE_CITACION, fecha);
        SolicitudPrueba citada = guardar(10L, true, EstadoSolicitud.CITADA, fecha);
        SolicitudPrueba realizada = guardar(10L, true, EstadoSolicitud.REALIZADA, fecha);
        guardar(10L, true, EstadoSolicitud.ANULADA, fecha);
        guardar(10L, false, EstadoSolicitud.PENDIENTE_CITACION, fecha);
        guardar(11L, true, EstadoSolicitud.PENDIENTE_CITACION, fecha);

        List<Long> ids = servicio.listarMisSeguimientos(PACIENTE).stream()
                .map(SolicitudPrueba::getId).toList();

        assertEquals(List.of(realizada.getId(), citada.getId(), pendiente.getId()), ids);
    }

    @Test
    void ordenaDelMasRecienteAlMasAntiguo() throws Exception {

        SolicitudPrueba antigua = guardar(10L, true, EstadoSolicitud.PENDIENTE_CITACION,
                LocalDateTime.of(2026, 10, 1, 9, 0));
        SolicitudPrueba reciente = guardar(10L, true, EstadoSolicitud.PENDIENTE_CITACION,
                LocalDateTime.of(2026, 12, 1, 9, 0));
        SolicitudPrueba sinFecha = guardar(10L, true, EstadoSolicitud.PENDIENTE_CITACION, null);

        List<Long> ids = servicio.listarMisSeguimientos(PACIENTE).stream()
                .map(SolicitudPrueba::getId).toList();

        assertEquals(List.of(reciente.getId(), antigua.getId(), sinFecha.getId()), ids);
    }

    @Test
    void sinSeguimientosDevuelveListaVacia() throws Exception {

        assertTrue(servicio.listarMisSeguimientos(PACIENTE).isEmpty());
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = "PACIENTE", mode = EnumSource.Mode.EXCLUDE)
    void otrosRolesNoTienenPermiso(Rol rol) {

        assertThrows(SinPermisoException.class,
                () -> servicio.listarMisSeguimientos(new Usuario("paciente1", rol)));
    }

    @Test
    void usuarioNuloNoTienePermiso() {

        assertThrows(SinPermisoException.class,
                () -> servicio.listarMisSeguimientos(null));
    }

    @Test
    void pacienteSinVincular() {

        assertThrows(PacienteNoVinculadoException.class,
                () -> servicio.listarMisSeguimientos(new Usuario("otro", Rol.PACIENTE)));
    }

    @Test
    void dependenciasObligatorias() {

        assertThrows(IllegalArgumentException.class,
                () -> new SeguimientosServiceImpl(null, new IdentidadPacienteMemoria(), citas()));
        assertThrows(IllegalArgumentException.class,
                () -> new SeguimientosServiceImpl(repositorio, null, citas()));
        assertThrows(IllegalArgumentException.class,
                () -> new SeguimientosServiceImpl(repositorio, new IdentidadPacienteMemoria(), null));
    }

    private static cita.CitasService citas() {
        return ServiciosCitasPrueba.citas(new CitasRepositorioMemoria(), new IdentidadPacienteMemoria());
    }
}
