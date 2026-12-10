package reporte;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import paciente.Paciente;
import paciente.PacientesRepositorioMemoria;
import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

import solicitud.EstadoSolicitud;
import solicitud.SolicitudPrueba;
import solicitud.SolicitudesRepositorioMemoria;
import solicitud.Prioridad;

import cita.Cita;
import cita.CitasRepositorioMemoria;
import cita.EstadoCita;

class EstadisticasGlobalesServiceImplTest {

    private PacientesRepositorioMemoria pacientes;
    private SolicitudesRepositorioMemoria solicitudes;
    private CitasRepositorioMemoria citas;
    private EstadisticasGlobalesServiceImpl servicio;

    private final Usuario administrador =
            new Usuario("admin", Rol.ADMINISTRADOR);

    @BeforeEach
    void preparar() {

        pacientes = new PacientesRepositorioMemoria();
        solicitudes = new SolicitudesRepositorioMemoria();
        citas = new CitasRepositorioMemoria();

        servicio = new EstadisticasGlobalesServiceImpl(
                pacientes, solicitudes, citas);
    }

    private Paciente crearPaciente(boolean activo) {

        Paciente paciente = new Paciente();
        paciente.setNombre("Paciente de prueba");
        paciente.setActivo(activo);

        return pacientes.guardar(paciente);
    }

    private void crearSolicitud(EstadoSolicitud estado) {

        SolicitudPrueba solicitud = new SolicitudPrueba(
                0L,
                1L,
                1L,
                1L,
                "Indicación de prueba",
                "Justificación de prueba",
                Prioridad.values()[0],
                LocalDateTime.of(2026, 12, 1, 10, 0),
                estado);

        solicitudes.guardar(solicitud);
    }

    private Cita crearCita(EstadoCita estado) {

        Cita cita = new Cita();

        cita.setPacienteId(1L);
        cita.setMedicoId(1L);
        cita.setTipoPruebaId(1L);
        cita.setFechaHora(
                LocalDateTime.of(2026, 12, 1, 10, 0));
        cita.setEstado(estado);

        return citas.guardar(cita);
    }

    @Test
    void generaEstadisticasSinDatos() throws Exception {

        EstadisticasGlobales resultado =
                servicio.generarEstadisticasGlobales(administrador);

        assertEquals(new EstadisticasGlobales(
                0, 0, 0,
                0, 0, 0, 0, 0,
                0, 0, 0, 0, 0), resultado);
    }

    @Test
    void cuentaPacientesActivos() throws Exception {

        crearPaciente(true);
        crearPaciente(true);

        EstadisticasGlobales resultado =
                servicio.generarEstadisticasGlobales(administrador);

        assertEquals(2, resultado.totalPacientes());
        assertEquals(2, resultado.pacientesActivos());
        assertEquals(0, resultado.pacientesInactivos());
    }

    @Test
    void cuentaPacientesInactivos() throws Exception {

        crearPaciente(false);
        crearPaciente(false);

        EstadisticasGlobales resultado =
                servicio.generarEstadisticasGlobales(administrador);

        assertEquals(2, resultado.totalPacientes());
        assertEquals(0, resultado.pacientesActivos());
        assertEquals(2, resultado.pacientesInactivos());
    }

    @Test
    void distinguePacientesActivosEInactivos() throws Exception {

        crearPaciente(true);
        crearPaciente(true);
        crearPaciente(false);

        EstadisticasGlobales resultado =
                servicio.generarEstadisticasGlobales(administrador);

        assertEquals(3, resultado.totalPacientes());
        assertEquals(2, resultado.pacientesActivos());
        assertEquals(1, resultado.pacientesInactivos());
    }

    @Test
    void cuentaSolicitudesPendientes() throws Exception {

        crearSolicitud(EstadoSolicitud.PENDIENTE_CITACION);

        EstadisticasGlobales resultado =
                servicio.generarEstadisticasGlobales(administrador);

        assertEquals(1, resultado.totalSolicitudes());
        assertEquals(1, resultado.solicitudesPendientes());
    }

    @Test
    void cuentaSolicitudesCitadas() throws Exception {

        crearSolicitud(EstadoSolicitud.CITADA);

        assertEquals(1, servicio
                .generarEstadisticasGlobales(administrador)
                .solicitudesCitadas());
    }

    @Test
    void cuentaSolicitudesRealizadas() throws Exception {

        crearSolicitud(EstadoSolicitud.REALIZADA);

        assertEquals(1, servicio
                .generarEstadisticasGlobales(administrador)
                .solicitudesRealizadas());
    }

    @Test
    void cuentaSolicitudesAnuladas() throws Exception {

        crearSolicitud(EstadoSolicitud.ANULADA);

        assertEquals(1, servicio
                .generarEstadisticasGlobales(administrador)
                .solicitudesAnuladas());
    }

    @Test
    void cuentaTodosLosEstadosDeSolicitud() throws Exception {

        crearSolicitud(EstadoSolicitud.PENDIENTE_CITACION);
        crearSolicitud(EstadoSolicitud.PENDIENTE_CITACION);
        crearSolicitud(EstadoSolicitud.CITADA);
        crearSolicitud(EstadoSolicitud.REALIZADA);
        crearSolicitud(EstadoSolicitud.ANULADA);

        EstadisticasGlobales resultado =
                servicio.generarEstadisticasGlobales(administrador);

        assertEquals(5, resultado.totalSolicitudes());
        assertEquals(2, resultado.solicitudesPendientes());
        assertEquals(1, resultado.solicitudesCitadas());
        assertEquals(1, resultado.solicitudesRealizadas());
        assertEquals(1, resultado.solicitudesAnuladas());
    }

    @Test
    void cuentaCitasProgramadas() throws Exception {

        crearCita(EstadoCita.PROGRAMADA);

        assertEquals(1, servicio
                .generarEstadisticasGlobales(administrador)
                .citasProgramadas());
    }

    @Test
    void cuentaCitasConfirmadas() throws Exception {

        crearCita(EstadoCita.CONFIRMADA);

        assertEquals(1, servicio
                .generarEstadisticasGlobales(administrador)
                .citasConfirmadas());
    }

    @Test
    void cuentaCitasCanceladas() throws Exception {

        crearCita(EstadoCita.CANCELADA);

        assertEquals(1, servicio
                .generarEstadisticasGlobales(administrador)
                .citasCanceladas());
    }

    @Test
    void cuentaCitasRealizadas() throws Exception {

        crearCita(EstadoCita.REALIZADA);

        assertEquals(1, servicio
                .generarEstadisticasGlobales(administrador)
                .citasRealizadas());
    }

    @Test
    void cuentaTodosLosEstadosDeCita() throws Exception {

        crearCita(EstadoCita.PROGRAMADA);
        crearCita(EstadoCita.CONFIRMADA);
        crearCita(EstadoCita.CANCELADA);
        crearCita(EstadoCita.CANCELADA);
        crearCita(EstadoCita.REALIZADA);

        EstadisticasGlobales resultado =
                servicio.generarEstadisticasGlobales(administrador);

        assertEquals(5, resultado.totalCitas());
        assertEquals(1, resultado.citasProgramadas());
        assertEquals(1, resultado.citasConfirmadas());
        assertEquals(2, resultado.citasCanceladas());
        assertEquals(1, resultado.citasRealizadas());
    }

    @Test
    void generaEstadisticasCombinadas() throws Exception {

        crearPaciente(true);
        crearPaciente(false);
        crearSolicitud(EstadoSolicitud.CITADA);
        crearCita(EstadoCita.CONFIRMADA);

        EstadisticasGlobales resultado =
                servicio.generarEstadisticasGlobales(administrador);

        assertEquals(new EstadisticasGlobales(
                2, 1, 1,
                1, 0, 1, 0, 0,
                1, 0, 1, 0, 0), resultado);
    }

    @Test
    void actualizaEstadisticasCuandoSeAnadenDatos() throws Exception {

        assertEquals(0, servicio
                .generarEstadisticasGlobales(administrador)
                .totalPacientes());

        crearPaciente(true);

        assertEquals(1, servicio
                .generarEstadisticasGlobales(administrador)
                .totalPacientes());
    }

    @Test
    void reflejaElCambioDeEstadoDeUnaCita() throws Exception {

        Cita cita = crearCita(EstadoCita.PROGRAMADA);

        assertEquals(1, servicio
                .generarEstadisticasGlobales(administrador)
                .citasProgramadas());

        cita.setEstado(EstadoCita.CANCELADA);
        citas.guardar(cita);

        EstadisticasGlobales resultado =
                servicio.generarEstadisticasGlobales(administrador);

        assertEquals(1, resultado.totalCitas());
        assertEquals(0, resultado.citasProgramadas());
        assertEquals(1, resultado.citasCanceladas());
    }

    @Test
    void generarEstadisticasNoModificaLosDatos() throws Exception {

        Paciente paciente = crearPaciente(false);
        crearSolicitud(EstadoSolicitud.CITADA);
        Cita cita = crearCita(EstadoCita.CONFIRMADA);

        EstadisticasGlobales primero =
                servicio.generarEstadisticasGlobales(administrador);

        EstadisticasGlobales segundo =
                servicio.generarEstadisticasGlobales(administrador);

        assertEquals(primero, segundo);
        assertEquals(1, pacientes.todos().size());
        assertEquals(1, solicitudes.todas().size());
        assertEquals(1, citas.todas().size());

        assertFalse(pacientes
                .buscarPorId(paciente.getId())
                .orElseThrow().isActivo());

        assertEquals(EstadoCita.CONFIRMADA,
                citas.buscarPorId(cita.getId())
                        .orElseThrow().getEstado());

        assertEquals(EstadoSolicitud.CITADA,
                solicitudes.todas().get(0).getEstado());
    }

    @Test
    void rechazaUsuarioPaciente() {

        Usuario usuario = new Usuario("paciente", Rol.PACIENTE);

        assertThrows(SinPermisoException.class,
                () -> servicio.generarEstadisticasGlobales(usuario));
    }

    @Test
    void rechazaUsuarioMedico() {

        Usuario usuario = new Usuario("medico", Rol.MEDICO);

        assertThrows(SinPermisoException.class,
                () -> servicio.generarEstadisticasGlobales(usuario));
    }

    @Test
    void rechazaPersonalAdministrativo() {

        Usuario usuario = new Usuario(
                "administrativo", Rol.PERSONAL_ADMINISTRATIVO);

        assertThrows(SinPermisoException.class,
                () -> servicio.generarEstadisticasGlobales(usuario));
    }

    @Test
    void rechazaUsuarioNulo() {

        assertThrows(SinPermisoException.class,
                () -> servicio.generarEstadisticasGlobales(null));
    }

    @Test
    void rechazaUsuarioSinRol() {

        Usuario usuario = new Usuario("usuario", null);

        assertThrows(SinPermisoException.class,
                () -> servicio.generarEstadisticasGlobales(usuario));
    }
}