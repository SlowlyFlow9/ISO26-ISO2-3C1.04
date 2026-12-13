package cita;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

import org.junit.jupiter.api.Test;

import agenda.AgendaMedica;
import agenda.AgendasRepositorioMemoria;
import agenda.HuecoAgenda;
import agenda.HuecosAgendaRepositorioMemoria;
import paciente.Paciente;
import paciente.PacientesRepositorioMemoria;
import paciente.ServidorDePrueba;
import solicitud.EstadoSolicitud;
import solicitud.Prioridad;
import solicitud.SolicitudPrueba;
import solicitud.SolicitudesRepositorioMemoria;

class CitasAdministracionServidorHttpTest {

    @Test
    void darReprogramarYCancelarUnaCita() throws Exception {
        var pacientes = new PacientesRepositorioMemoria();
        var solicitudes = new SolicitudesRepositorioMemoria();
        var agendas = new AgendasRepositorioMemoria();
        var huecos = new HuecosAgendaRepositorioMemoria();

        Paciente ana = new Paciente();
        ana.setNombre("Ana");
        ana.setApellidos("García");
        ana.setDni("12345678Z");
        ana.setActivo(true);
        long paciente = pacientes.guardar(ana).getId();
        long solicitud = solicitudes.guardar(new SolicitudPrueba(0, paciente, 5, 3, "Dolor", "Control",
                Prioridad.ORDINARIA, LocalDateTime.of(2026, 11, 20, 10, 0),
                EstadoSolicitud.PENDIENTE_CITACION)).getId();
        AgendaMedica agenda = new AgendaMedica();
        agenda.setMedicoId(2);
        agenda.setFecha(LocalDate.of(2027, 1, 10));
        agenda.setHoraInicio(LocalTime.of(8, 0));
        agenda.setHoraFin(LocalTime.of(14, 0));
        agenda.setActivo(true);
        long idAgenda = agendas.guardar(agenda).getId();
        long[] hueco = new long[2];
        for (int i = 0; i < 2; i++) {
            HuecoAgenda h = new HuecoAgenda();
            h.setAgendaId(idAgenda);
            h.setHoraInicio(LocalTime.of(9 + i, 0));
            h.setHoraFin(LocalTime.of(9 + i, 30));
            hueco[i] = huecos.guardar(h).getId();
        }

        try (ServidorDePrueba s = new ServidorDePrueba()) {
            CitasAdministracionServidorHttp.registrar(s.http, new CitasAdministracionServiceImpl(
                    new CitasRepositorioMemoria(), solicitudes, pacientes, agendas, huecos));
            String pa = "PERSONAL_ADMINISTRATIVO";
            String base = "/citas-administracion";
            String alta = "{\"solicitudId\":" + solicitud + ",\"huecoId\":" + hueco[0] + "}";

            assertEquals(403, s.pedir("MEDICO", "GET", base + "/huecos", null).statusCode());
            assertTrue(s.pedir(pa, "GET", base + "/huecos", null).body().contains("\"horaFin\":\"09:30\""));
            assertTrue(s.pedir(pa, "GET", base + "/solicitudes?pacienteId=" + paciente, null)
                    .body().contains("Dolor"));
            var creada = s.pedir(pa, "POST", base + "/citas", alta);
            assertEquals(201, creada.statusCode());
            String cita = base + "/citas/" + creada.body().replaceAll(".*?\"id\":(\\d+).*", "$1");
            assertEquals(409, s.pedir(pa, "POST", base + "/citas", alta).statusCode());
            assertEquals(200, s.pedir(pa, "GET", cita, null).statusCode());
            assertTrue(s.pedir(pa, "GET", base + "/citas?pacienteId=" + paciente, null)
                    .body().contains("PROGRAMADA"));
            assertEquals(200, s.pedir(pa, "POST", cita + "/reprogramar",
                    "{\"huecoId\":" + hueco[1] + "}").statusCode());
            assertEquals(409, s.pedir(pa, "POST", cita + "/reprogramar", "{\"huecoId\":999}").statusCode());
            assertTrue(s.pedir(pa, "POST", cita + "/cancelar", null).body().contains("CANCELADA"));
            assertEquals(409, s.pedir(pa, "POST", cita + "/cancelar", null).statusCode());
            assertEquals(404, s.pedir(pa, "GET", base + "/citas/999", null).statusCode());
            assertEquals(404, s.pedir(pa, "GET", base + "/citas?pacienteId=999", null).statusCode());
            assertEquals(404, s.pedir(pa, "POST", base + "/citas",
                    "{\"solicitudId\":999,\"huecoId\":1}").statusCode());
            assertEquals(400, s.pedir(pa, "GET", base + "/citas", null).statusCode());
            assertEquals(404, s.pedir(pa, "GET", base + "/otra", null).statusCode());
        }
    }
}
