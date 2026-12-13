package tipoprueba;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import paciente.ServidorFalso;
import paciente.Usuario;

class TiposPruebaServiceHttpTest {

    private static final DatosTipoPrueba DATOS = new DatosTipoPrueba("TAC", "", 20, false, "");

    @Test
    void operacionesYErrores() throws Exception {
        try (ServidorFalso s = new ServidorFalso()) {
            var servicio = new TiposPruebaServiceHttp(
                    s.url(), new Usuario("a", paciente.Rol.ADMINISTRADOR));
            s.responder(200, "{\"id\":3,\"nombre\":\"TAC\",\"activo\":true}");
            assertEquals(3, servicio.crear(DATOS).getId());
            assertEquals(3, servicio.modificar(3, DATOS).getId());
            assertEquals("TAC", servicio.consultar(3).getNombre());
            servicio.desactivar(3);
            assertEquals("DELETE /tipos-prueba/3?confirmado=true", s.recibido);
            s.responder(200, "[]");
            assertEquals(0, servicio.listar(null).size());
            assertEquals(0, servicio.listar(
                    new FiltroTipoPrueba("a b", FiltroTipoPrueba.Estado.ACTIVOS)).size());
            assertEquals("GET /tipos-prueba?estado=ACTIVOS&texto=a+b", s.recibido);
            s.responder(200, "2");
            assertEquals(2, servicio.contarPruebasPendientes(3));
            s.error(409, "NOMBRE_DUPLICADO");
            assertThrows(NombreDuplicadoException.class, () -> servicio.crear(DATOS));
            s.error(400, "DATOS_INVALIDOS");
            assertThrows(ServicioException.class, () -> servicio.crear(DATOS));
        }
        var sinServidor = new TiposPruebaServiceHttp("http://127.0.0.1:1", null);
        assertThrows(ServicioException.class, () -> sinServidor.consultar(1));
    }
}
