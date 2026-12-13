package agenda;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;

import paciente.Rol;
import paciente.ServicioNoDisponibleException;
import paciente.ServidorFalso;
import paciente.SinPermisoException;
import paciente.Usuario;

class AgendasAdministracionServiceHttpTest {

    private static final Usuario PA = new Usuario("pa", Rol.PERSONAL_ADMINISTRATIVO);

    @Test
    void operacionesYErrores() throws Exception {
        try (ServidorFalso s = new ServidorFalso()) {
            var servicio = new AgendasAdministracionServiceHttp(s.url());
            var datos = new AgendaMedica();
            s.responder(200, "{\"id\":5,\"medicoId\":2,\"fecha\":\"2027-01-10\"}");
            assertEquals(5L, servicio.crear(PA, datos).getId());
            assertEquals(5L, servicio.modificar(PA, 5, datos).getId());
            assertEquals(2, servicio.consultar(PA, 5).getMedicoId());
            s.responder(200, "true");
            servicio.eliminar(PA, 5);
            assertEquals("DELETE /agendas-medicas/5", s.recibido);
            s.responder(200, "[]");
            assertEquals(0, servicio.listar(PA, 2L, LocalDate.of(2027, 1, 10), true).size());
            assertEquals("GET /agendas-medicas?medicoId=2&fecha=2027-01-10&activo=true", s.recibido);
            s.error(403, "SIN_PERMISO");
            assertThrows(SinPermisoException.class, () -> servicio.listar(PA, null, null, null));
            s.error(400, "DATOS_INVALIDOS");
            assertThrows(DatosAgendaInvalidosException.class, () -> servicio.crear(PA, datos));
            s.error(404, "NO_ENCONTRADO");
            assertThrows(AgendaNoEncontradaException.class, () -> servicio.consultar(PA, 5));
            s.error(500, "ERROR");
            assertThrows(ServicioNoDisponibleException.class, () -> servicio.consultar(PA, 5));
        }
    }
}
