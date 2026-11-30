package incidencia;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import cita.Cita;
import cita.CitaNoEncontradaException;
import cita.CitasRepositorioMemoria;
import cita.CitasService;
import cita.ServiciosCitasPrueba;
import cita.EstadoCita;
import cita.IdentidadPacienteMemoria;
import cita.PacienteNoVinculadoException;
import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

class IncidenciasPacienteServiceImplTest {

    private IncidenciasPacienteRepositorioMemoria repositorio;
    private CitasRepositorioMemoria citas;
    private IdentidadPacienteMemoria identidad;
    private IncidenciasPacienteServiceImpl servicio;

    private final Usuario paciente =
            new Usuario("paciente1", Rol.PACIENTE);

    @BeforeEach
    void preparar() {

        repositorio = new IncidenciasPacienteRepositorioMemoria();
        citas = new CitasRepositorioMemoria();
        identidad = new IdentidadPacienteMemoria();

        identidad.vincular("paciente1", 10L);

        CitasService servicioCitas =
                ServiciosCitasPrueba.citas(citas, identidad);

        servicio = new IncidenciasPacienteServiceImpl(
                repositorio, identidad, servicioCitas);
    }

    private Cita crearCita(long pacienteId) {

        Cita cita = new Cita();
        cita.setPacienteId(pacienteId);
        cita.setMedicoId(20L);
        cita.setTipoPruebaId(30L);
        cita.setFechaHora(
                LocalDateTime.of(2026, 12, 1, 10, 0));
        cita.setEstado(EstadoCita.PROGRAMADA);

        return citas.guardar(cita);
    }

    @Test
    void registrarIncidenciaSinCita() throws Exception {

        var incidencia = servicio.comunicarIncidencia(
                paciente,
                new DatosIncidenciaPaciente(
                        "  Problema con la aplicacion  ", null));

        assertNotNull(incidencia.id());
        assertEquals(10L, incidencia.pacienteId());
        assertEquals("Problema con la aplicacion",
                incidencia.descripcion());
        assertNotNull(incidencia.fechaHora());
        assertNull(incidencia.citaId());
    }

    @Test
    void registrarIncidenciaConCitaPropia() throws Exception {

        Cita cita = crearCita(10L);

        var incidencia = servicio.comunicarIncidencia(
                paciente,
                new DatosIncidenciaPaciente(
                        "Error en mi cita", cita.getId()));

        assertEquals(cita.getId(), incidencia.citaId());
        assertEquals(10L, incidencia.pacienteId());
        assertTrue(
                repositorio.buscarPorId(
                        incidencia.id()).isPresent());
    }

    @Test
    void noModificaLaCita() throws Exception {

        Cita cita = crearCita(10L);

        servicio.comunicarIncidencia(
                paciente,
                new DatosIncidenciaPaciente(
                        "Tengo una incidencia", cita.getId()));

        assertEquals(EstadoCita.PROGRAMADA,
                citas.buscarPorId(
                        cita.getId()).orElseThrow().getEstado());
    }

    @Test
    void guardaVariasIncidencias() throws Exception {

        var primera = servicio.comunicarIncidencia(
                paciente,
                new DatosIncidenciaPaciente("Primera", null));

        var segunda = servicio.comunicarIncidencia(
                paciente,
                new DatosIncidenciaPaciente("Segunda", null));

        assertNotEquals(primera.id(), segunda.id());
        assertEquals("Primera",
                repositorio.buscarPorId(
                        primera.id()).orElseThrow().descripcion());
    }

    @Test
    void rechazaDescripcionInvalida() {

        assertThrows(IllegalArgumentException.class,
                () -> servicio.comunicarIncidencia(
                        paciente,
                        new DatosIncidenciaPaciente("   ", null)));

        assertThrows(IllegalArgumentException.class,
                () -> servicio.comunicarIncidencia(
                        paciente,
                        new DatosIncidenciaPaciente(null, null)));

        assertThrows(IllegalArgumentException.class,
                () -> servicio.comunicarIncidencia(
                        paciente, null));
    }

    @Test
    void rechazaIdentificadorInvalido() {

        assertThrows(IllegalArgumentException.class,
                () -> servicio.comunicarIncidencia(
                        paciente,
                        new DatosIncidenciaPaciente(
                                "Problema", -1L)));
    }

    @Test
    void rechazaCitaAjena() {

        Cita ajena = crearCita(20L);

        assertThrows(CitaNoEncontradaException.class,
                () -> servicio.comunicarIncidencia(
                        paciente,
                        new DatosIncidenciaPaciente(
                                "Problema", ajena.getId())));
    }

    @Test
    void rechazaCitaInexistente() {

        assertThrows(CitaNoEncontradaException.class,
                () -> servicio.comunicarIncidencia(
                        paciente,
                        new DatosIncidenciaPaciente(
                                "Problema", 999L)));
    }

    @Test
    void rechazaUsuarioSinPermiso() {

        Usuario medico = new Usuario("medico", Rol.MEDICO);

        assertThrows(SinPermisoException.class,
                () -> servicio.comunicarIncidencia(
                        medico,
                        new DatosIncidenciaPaciente(
                                "Problema", null)));
    }

    @Test
    void rechazaUsuarioNulo() {

        assertThrows(SinPermisoException.class,
                () -> servicio.comunicarIncidencia(
                        null,
                        new DatosIncidenciaPaciente(
                                "Problema", null)));
    }

    @Test
    void rechazaPacienteNoVinculado() {

        Usuario desconocido =
                new Usuario("desconocido", Rol.PACIENTE);

        assertThrows(PacienteNoVinculadoException.class,
                () -> servicio.comunicarIncidencia(
                        desconocido,
                        new DatosIncidenciaPaciente(
                                "Problema", null)));
    }

    @Test
    void rechazaDependenciasNulas() {

        assertThrows(IllegalArgumentException.class,
                () -> new IncidenciasPacienteServiceImpl(
                        null, identidad,
                        ServiciosCitasPrueba.citas(citas, identidad)));

        assertThrows(IllegalArgumentException.class,
                () -> new IncidenciasPacienteServiceImpl(
                        repositorio, null,
                        ServiciosCitasPrueba.citas(citas, identidad)));

        assertThrows(IllegalArgumentException.class,
                () -> new IncidenciasPacienteServiceImpl(
                        repositorio, identidad, null));
    }
}
