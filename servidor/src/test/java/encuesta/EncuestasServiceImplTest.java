package encuesta;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import cita.Cita;
import cita.CitaNoEncontradaException;
import cita.CitasRepositorioMemoria;
import cita.EstadoCita;
import cita.IdentidadPacienteMemoria;
import cita.PacienteNoVinculadoException;
import cita.ServiciosCitasPrueba;
import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

class EncuestasServiceImplTest {

    private EncuestasRepositorioMemoria repositorio;
    private CitasRepositorioMemoria citas;
    private IdentidadPacienteMemoria identidad;
    private EncuestasServiceImpl servicio;

    private final Usuario paciente = new Usuario("paciente1", Rol.PACIENTE);

    @BeforeEach
    void preparar() {

        repositorio = new EncuestasRepositorioMemoria();
        citas = new CitasRepositorioMemoria();
        identidad = new IdentidadPacienteMemoria();

        identidad.vincular("paciente1", 10L);
        identidad.vincular("paciente2", 11L);

        servicio = new EncuestasServiceImpl(
                repositorio, identidad, ServiciosCitasPrueba.citas(citas, identidad));
    }

    private Cita crearCita(long pacienteId, EstadoCita estado) {

        Cita cita = new Cita();
        cita.setPacienteId(pacienteId);
        cita.setMedicoId(20L);
        cita.setTipoPruebaId(30L);
        cita.setFechaHora(LocalDateTime.of(2026, 11, 20, 10, 0));
        cita.setEstado(estado);

        return citas.guardar(cita);
    }

    // ---- dependencias

    @Test
    void constructorExigeLasDependencias() {

        var citasService = ServiciosCitasPrueba.citas(citas, identidad);

        assertThrows(IllegalArgumentException.class,
                () -> new EncuestasServiceImpl(null, identidad, citasService));
        assertThrows(IllegalArgumentException.class,
                () -> new EncuestasServiceImpl(repositorio, null, citasService));
        assertThrows(IllegalArgumentException.class,
                () -> new EncuestasServiceImpl(repositorio, identidad, null));
    }

    // ---- listar pendientes

    @Test
    void pendientesSoloIncluyeCitasRealizadasPropiasSinEncuesta() throws Exception {

        Cita realizada = crearCita(10L, EstadoCita.REALIZADA);
        Cita valorada = crearCita(10L, EstadoCita.REALIZADA);
        crearCita(10L, EstadoCita.PROGRAMADA);
        crearCita(10L, EstadoCita.CANCELADA);
        crearCita(11L, EstadoCita.REALIZADA);

        servicio.responder(paciente, new DatosEncuesta(valorada.getId(), 5, null));

        List<Cita> pendientes = servicio.listarPendientes(paciente);

        assertEquals(1, pendientes.size());
        assertEquals(realizada.getId(), pendientes.get(0).getId());
    }

    @Test
    void pendientesVacioSiNoHayPruebasRealizadas() throws Exception {

        crearCita(10L, EstadoCita.CONFIRMADA);

        assertTrue(servicio.listarPendientes(paciente).isEmpty());
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = "PACIENTE", mode = EnumSource.Mode.EXCLUDE)
    void pendientesSoloParaElRolPaciente(Rol rol) {

        assertThrows(SinPermisoException.class,
                () -> servicio.listarPendientes(new Usuario("otro", rol)));
    }

    @Test
    void pendientesSinUsuarioLanzaSinPermiso() {
        assertThrows(SinPermisoException.class, () -> servicio.listarPendientes(null));
    }

    // ---- responder

    @Test
    void responderRegistraLaEncuesta() throws Exception {

        Cita cita = crearCita(10L, EstadoCita.REALIZADA);

        EncuestaSatisfaccion encuesta = servicio.responder(
                paciente, new DatosEncuesta(cita.getId(), 4, "  Muy amables  "));

        assertNotNull(encuesta.id());
        assertEquals(10L, encuesta.pacienteId());
        assertEquals(cita.getId(), encuesta.citaId());
        assertEquals(4, encuesta.puntuacion());
        assertEquals("Muy amables", encuesta.comentario());
        assertNotNull(encuesta.fechaHora());
        assertTrue(repositorio.existePorCita(cita.getId()));
    }

    @Test
    void responderSinComentarioLoGuardaVacio() throws Exception {

        Cita cita = crearCita(10L, EstadoCita.REALIZADA);

        assertNull(servicio.responder(paciente, new DatosEncuesta(cita.getId(), 3, null))
                .comentario());
    }

    @Test
    void comentarioEnBlancoSeGuardaVacio() throws Exception {

        Cita cita = crearCita(10L, EstadoCita.REALIZADA);

        assertNull(servicio.responder(paciente, new DatosEncuesta(cita.getId(), 3, "   "))
                .comentario());
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 5})
    void aceptaLosLimitesDeLaPuntuacion(int puntuacion) throws Exception {

        Cita cita = crearCita(10L, EstadoCita.REALIZADA);

        assertEquals(puntuacion,
                servicio.responder(paciente, new DatosEncuesta(cita.getId(), puntuacion, null))
                        .puntuacion());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 6, -1})
    void rechazaPuntuacionFueraDeRango(int puntuacion) {

        Cita cita = crearCita(10L, EstadoCita.REALIZADA);

        assertThrows(IllegalArgumentException.class, () -> servicio.responder(
                paciente, new DatosEncuesta(cita.getId(), puntuacion, null)));
        assertFalse(repositorio.existePorCita(cita.getId()));
    }

    @Test
    void rechazaPuntuacionNula() {

        Cita cita = crearCita(10L, EstadoCita.REALIZADA);

        assertThrows(IllegalArgumentException.class, () -> servicio.responder(
                paciente, new DatosEncuesta(cita.getId(), null, null)));
    }

    @Test
    void aceptaComentarioDe500CaracteresYRechazaDe501() throws Exception {

        Cita cita = crearCita(10L, EstadoCita.REALIZADA);
        Cita otra = crearCita(10L, EstadoCita.REALIZADA);

        assertEquals(500, servicio.responder(
                paciente, new DatosEncuesta(cita.getId(), 4, "a".repeat(500)))
                .comentario().length());

        assertThrows(IllegalArgumentException.class, () -> servicio.responder(
                paciente, new DatosEncuesta(otra.getId(), 4, "a".repeat(501))));
    }

    @Test
    void rechazaDatosNulosYCitaNoValida() {

        assertThrows(IllegalArgumentException.class, () -> servicio.responder(paciente, null));
        assertThrows(IllegalArgumentException.class,
                () -> servicio.responder(paciente, new DatosEncuesta(null, 4, null)));
        assertThrows(IllegalArgumentException.class,
                () -> servicio.responder(paciente, new DatosEncuesta(0L, 4, null)));
    }

    @Test
    void noSePuedeValorarDosVecesLaMismaCita() throws Exception {

        Cita cita = crearCita(10L, EstadoCita.REALIZADA);

        servicio.responder(paciente, new DatosEncuesta(cita.getId(), 4, null));

        assertThrows(CitaNoValorableException.class, () -> servicio.responder(
                paciente, new DatosEncuesta(cita.getId(), 2, null)));
        assertEquals(1, repositorio.listarPorPaciente(10L).size());
    }

    @ParameterizedTest
    @EnumSource(value = EstadoCita.class, names = "REALIZADA", mode = EnumSource.Mode.EXCLUDE)
    void noSePuedeValorarUnaCitaNoRealizada(EstadoCita estado) {

        Cita cita = crearCita(10L, estado);

        assertThrows(CitaNoValorableException.class, () -> servicio.responder(
                paciente, new DatosEncuesta(cita.getId(), 4, null)));
    }

    @Test
    void citaInexistenteLanzaNoEncontrada() {

        assertThrows(CitaNoEncontradaException.class, () -> servicio.responder(
                paciente, new DatosEncuesta(999L, 4, null)));
    }

    @Test
    void citaDeOtroPacienteLanzaNoEncontrada() {

        Cita ajena = crearCita(11L, EstadoCita.REALIZADA);

        assertThrows(CitaNoEncontradaException.class, () -> servicio.responder(
                paciente, new DatosEncuesta(ajena.getId(), 4, null)));
        assertFalse(repositorio.existePorCita(ajena.getId()));
    }

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = "PACIENTE", mode = EnumSource.Mode.EXCLUDE)
    void responderSoloParaElRolPaciente(Rol rol) {

        Cita cita = crearCita(10L, EstadoCita.REALIZADA);

        assertThrows(SinPermisoException.class, () -> servicio.responder(
                new Usuario("otro", rol), new DatosEncuesta(cita.getId(), 4, null)));
    }

    @Test
    void pacienteSinVincularLanzaError() {

        Cita cita = crearCita(10L, EstadoCita.REALIZADA);

        assertThrows(PacienteNoVinculadoException.class, () -> servicio.responder(
                new Usuario("desconocido", Rol.PACIENTE),
                new DatosEncuesta(cita.getId(), 4, null)));
    }
}
