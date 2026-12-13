package cita;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalTime;

import org.junit.jupiter.api.Test;

import paciente.PacienteNoEncontradoException;
import paciente.Rol;
import paciente.ServicioNoDisponibleException;
import paciente.ServidorFalso;
import paciente.SinPermisoException;
import paciente.Usuario;

class CitasAdministracionServiceHttpTest {

    private static final Usuario PA = new Usuario("pa", Rol.PERSONAL_ADMINISTRATIVO);
    private static final String CITA =
            "{\"id\":7,\"fechaHora\":\"2027-01-10T09:00\",\"estado\":\"PROGRAMADA\"}";

    @Test
    void leeLasRespuestasCorrectas() throws Exception {
        try (ServidorFalso s = new ServidorFalso()) {
            var servicio = new CitasAdministracionServiceHttp(s.url());
            s.responder(201, CITA);
            assertEquals(7L, servicio.asignar(PA, 1, 2).getId());
            assertEquals("POST /citas-administracion/citas", s.recibido);
            s.responder(200, CITA);
            assertEquals(7L, servicio.reprogramar(PA, 7, 2).getId());
            assertEquals(7L, servicio.cancelar(PA, 7).getId());
            assertEquals(7L, servicio.consultarCita(PA, 7).getId());
            s.responder(200, "[" + CITA + "]");
            assertEquals(1, servicio.listarCitasDePaciente(PA, 1).size());
            s.responder(200, "[]");
            assertEquals(0, servicio.listarSolicitudesPendientes(PA, 1).size());
            s.responder(200, "[{\"id\":1,\"fecha\":\"2027-01-10\",\"horaInicio\":\"09:00\","
                    + "\"horaFin\":\"09:30\",\"medicoId\":2}]");
            assertEquals(LocalTime.of(9, 30), servicio.listarHuecosLibres(PA).get(0).horaFin());
        }
    }

    @Test
    void traduceLosErrores() throws Exception {
        try (ServidorFalso s = new ServidorFalso()) {
            var servicio = new CitasAdministracionServiceHttp(s.url());
            s.error(403, "SIN_PERMISO");
            assertThrows(SinPermisoException.class, () -> servicio.listarHuecosLibres(PA));
            s.error(404, "SOLICITUD_NO_ENCONTRADA");
            assertThrows(SolicitudNoEncontradaException.class, () -> servicio.asignar(PA, 1, 2));
            s.error(409, "SOLICITUD_NO_CITABLE");
            assertThrows(SolicitudNoCitableException.class, () -> servicio.asignar(PA, 1, 2));
            s.error(409, "PACIENTE_INACTIVO");
            assertThrows(PacienteInactivoException.class, () -> servicio.asignar(PA, 1, 2));
            s.error(409, "HUECO_NO_DISPONIBLE");
            assertThrows(HuecoNoDisponibleException.class, () -> servicio.asignar(PA, 1, 2));
            assertThrows(HuecoNoDisponibleException.class, () -> servicio.reprogramar(PA, 1, 2));
            s.error(404, "PACIENTE_NO_ENCONTRADO");
            assertThrows(PacienteNoEncontradoException.class, () -> servicio.asignar(PA, 1, 2));
            assertThrows(PacienteNoEncontradoException.class, () -> servicio.listarCitasDePaciente(PA, 1));
            assertThrows(PacienteNoEncontradoException.class,
                    () -> servicio.listarSolicitudesPendientes(PA, 1));
            s.error(404, "CITA_NO_ENCONTRADA");
            assertThrows(CitaNoEncontradaException.class, () -> servicio.consultarCita(PA, 1));
            assertThrows(CitaNoEncontradaException.class, () -> servicio.cancelar(PA, 1));
            assertThrows(CitaNoEncontradaException.class, () -> servicio.reprogramar(PA, 1, 2));
            s.error(409, "CITA_NO_MODIFICABLE");
            assertThrows(CitaNoModificableException.class, () -> servicio.cancelar(PA, 1));
            assertThrows(CitaNoModificableException.class, () -> servicio.reprogramar(PA, 1, 2));
            s.error(500, "ERROR");
            assertThrows(ServicioNoDisponibleException.class, () -> servicio.consultarCita(PA, 1));
        }
    }
}
