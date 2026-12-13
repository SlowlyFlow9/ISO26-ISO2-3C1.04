package protocolo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import paciente.Rol;
import paciente.ServicioNoDisponibleException;
import paciente.ServidorFalso;
import paciente.SinPermisoException;
import paciente.Usuario;

class ProtocolosPruebaServiceHttpTest {

    private static final Usuario ADMIN = new Usuario("a", Rol.ADMINISTRADOR);

    @Test
    void operacionesYErrores() throws Exception {
        try (ServidorFalso s = new ServidorFalso()) {
            var servicio = new ProtocolosPruebaServiceHttp(s.url());
            var datos = new ProtocoloPrueba();
            s.responder(200, "{\"id\":4,\"nombre\":\"P\",\"activo\":true}");
            assertEquals(4L, servicio.crear(ADMIN, datos).getId());
            assertEquals(4L, servicio.modificar(ADMIN, 4, datos).getId());
            assertEquals("P", servicio.consultar(ADMIN, 4).getNombre());
            servicio.desactivar(ADMIN, 4);
            assertEquals("DELETE /protocolos/4", s.recibido);
            s.responder(200, "[]");
            assertEquals(0, servicio.listar(ADMIN, 1L, true).size());
            assertEquals("GET /protocolos?tipoPruebaId=1&activo=true", s.recibido);
            s.error(403, "SIN_PERMISO");
            assertThrows(SinPermisoException.class, () -> servicio.crear(ADMIN, datos));
            s.error(400, "DATOS_INVALIDOS");
            assertThrows(DatosProtocoloInvalidosException.class, () -> servicio.crear(ADMIN, datos));
            s.error(404, "TIPO_NO_ENCONTRADO");
            assertThrows(TipoPruebaNoEncontradoException.class, () -> servicio.crear(ADMIN, datos));
            assertThrows(TipoPruebaNoEncontradoException.class, () -> servicio.modificar(ADMIN, 4, datos));
            s.error(404, "PROTOCOLO_NO_ENCONTRADO");
            assertThrows(ProtocoloNoEncontradoException.class, () -> servicio.consultar(ADMIN, 4));
            assertThrows(ProtocoloNoEncontradoException.class, () -> servicio.desactivar(ADMIN, 4));
            s.error(500, "ERROR");
            assertThrows(ServicioNoDisponibleException.class, () -> servicio.listar(ADMIN, null, null));
        }
    }
}
