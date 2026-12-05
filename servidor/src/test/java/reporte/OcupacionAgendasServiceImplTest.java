package reporte;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import agenda.AgendaMedica;
import agenda.AgendasRepositorioMemoria;
import agenda.HuecoAgenda;
import agenda.HuecosAgendaRepositorioMemoria;
import cita.Cita;
import cita.CitasRepositorioMemoria;
import cita.EstadoCita;
import paciente.DatosInvalidosException;
import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

class OcupacionAgendasServiceImplTest {

    private static final LocalDate DESDE =
            LocalDate.of(2026, 12, 1);
    private static final LocalDate HASTA =
            LocalDate.of(2026, 12, 3);

    private AgendasRepositorioMemoria agendas;
    private HuecosAgendaRepositorioMemoria huecos;
    private CitasRepositorioMemoria citas;
    private OcupacionAgendasService servicio;

    private final Usuario administrativo =
            new Usuario("administrativo",
                    Rol.PERSONAL_ADMINISTRATIVO);
    private final Usuario medico =
            new Usuario("medico", Rol.MEDICO);

    @BeforeEach
    void preparar() {
        agendas = new AgendasRepositorioMemoria();
        huecos = new HuecosAgendaRepositorioMemoria();
        citas = new CitasRepositorioMemoria();
        servicio = new OcupacionAgendasServiceImpl(
                agendas, huecos, citas);
    }

    private AgendaMedica crearAgenda(
            LocalDate fecha,
            long medicoId,
            boolean activa) {
        AgendaMedica agenda = new AgendaMedica();
        agenda.setMedicoId(medicoId);
        agenda.setFecha(fecha);
        agenda.setHoraInicio(LocalTime.of(8, 0));
        agenda.setHoraFin(LocalTime.of(12, 0));
        agenda.setActivo(activa);
        return agendas.guardar(agenda);
    }

    private HuecoAgenda crearHueco(
            AgendaMedica agenda,
            boolean bloqueado) {
        HuecoAgenda hueco = new HuecoAgenda();
        hueco.setAgendaId(agenda.getId());
        hueco.setHoraInicio(LocalTime.of(8, 0));
        hueco.setHoraFin(LocalTime.of(9, 0));
        hueco.setBloqueado(bloqueado);
        return huecos.guardar(hueco);
    }

    private void crearCita(Long huecoId, EstadoCita estado) {
        Cita cita = new Cita();
        cita.setHuecoId(huecoId);
        cita.setEstado(estado);
        citas.guardar(cita);
    }

    @Test
    void cuentaCitasPorAgendaYRespetaElPeriodoInclusivo()
            throws Exception {
        AgendaMedica agendaInicial =
                crearAgenda(DESDE, 10, true);
        HuecoAgenda programado =
                crearHueco(agendaInicial, false);
        HuecoAgenda realizada =
                crearHueco(agendaInicial, false);
        HuecoAgenda bloqueado =
                crearHueco(agendaInicial, true);
        crearHueco(agendaInicial, false);
        crearCita(programado.getId(), EstadoCita.PROGRAMADA);
        crearCita(realizada.getId(), EstadoCita.REALIZADA);
        crearCita(bloqueado.getId(), EstadoCita.CONFIRMADA);

        AgendaMedica agendaFinal =
                crearAgenda(HASTA, 20, false);
        HuecoAgenda cancelado =
                crearHueco(agendaFinal, false);
        crearCita(cancelado.getId(), EstadoCita.CANCELADA);

        crearAgenda(DESDE.minusDays(1), 10, true);
        crearAgenda(HASTA.plusDays(1), 10, true);

        InformeOcupacionAgendas informe = servicio.generar(
                administrativo, DESDE, HASTA, null, null);

        assertEquals("2026-12-01", informe.desde());
        assertEquals("2026-12-03", informe.hasta());
        assertEquals(2, informe.agendas().size());

        var primera = informe.agendas().get(0);
        assertEquals(agendaInicial.getId(), primera.agendaId());
        assertEquals(10, primera.medicoId());
        assertEquals("2026-12-01", primera.fecha());
        assertEquals(2, primera.huecosOcupados());
        assertEquals(3, primera.capacidad());
        assertEquals(200.0 / 3.0, primera.porcentajeOcupacion(),
                0.0001);

        var segunda = informe.agendas().get(1);
        assertEquals(agendaFinal.getId(), segunda.agendaId());
        assertEquals(0, segunda.huecosOcupados());
        assertEquals(1, segunda.capacidad());
        assertEquals(0.0, segunda.porcentajeOcupacion());
    }

    @Test
    void conservaAgendaSinCapacidadConPorcentajeNulo()
            throws Exception {
        AgendaMedica agenda = crearAgenda(DESDE, 10, true);
        crearHueco(agenda, true);

        var fila = servicio.generar(
                administrativo, DESDE, HASTA, null, null)
                .agendas().get(0);

        assertEquals(0, fila.huecosOcupados());
        assertEquals(0, fila.capacidad());
        assertNull(fila.porcentajeOcupacion());
    }

    @Test
    void aplicaFiltrosCombinablesPorMedicoYAgenda()
            throws Exception {
        AgendaMedica agendaUno =
                crearAgenda(DESDE, 10, true);
        AgendaMedica agendaDos =
                crearAgenda(HASTA, 20, false);

        assertEquals(1, servicio.generar(
                administrativo, DESDE, HASTA, 10L, null)
                .agendas().size());
        assertEquals(1, servicio.generar(
                administrativo, DESDE, HASTA, null,
                agendaDos.getId()).agendas().size());
        assertTrue(servicio.generar(
                administrativo, DESDE, HASTA, 10L,
                agendaDos.getId()).agendas().isEmpty());
        assertEquals(agendaUno.getId(), servicio.generar(
                administrativo, DESDE, HASTA, 10L,
                agendaUno.getId()).agendas().get(0).agendaId());
    }

    @Test
    void devuelveVacioSiNoHayAgendasEnElPeriodo()
            throws Exception {
        var informe = servicio.generar(
                administrativo, DESDE, HASTA, null, null);

        assertTrue(informe.agendas().isEmpty());
    }

    @Test
    void exigeRolAdministrativo() {
        assertThrows(SinPermisoException.class,
                () -> servicio.generar(
                        medico, DESDE, HASTA, null, null));
        assertThrows(SinPermisoException.class,
                () -> servicio.generar(
                        null, DESDE, HASTA, null, null));
    }

    @Test
    void rechazaFechasYFiltrosInvalidos() {
        assertThrows(DatosInvalidosException.class,
                () -> servicio.generar(
                        administrativo, null, HASTA, null, null));
        assertThrows(DatosInvalidosException.class,
                () -> servicio.generar(
                        administrativo, DESDE, null, null, null));
        assertThrows(DatosInvalidosException.class,
                () -> servicio.generar(
                        administrativo, HASTA, DESDE, null, null));
        assertThrows(DatosInvalidosException.class,
                () -> servicio.generar(
                        administrativo, DESDE, HASTA, 0L, null));
        assertThrows(DatosInvalidosException.class,
                () -> servicio.generar(
                        administrativo, DESDE, HASTA, null, -1L));
    }
}
