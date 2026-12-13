package protocolo;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import paciente.ServidorDePrueba;

class ProtocolosPruebaServidorHttpTest {

    private static final String PROTOCOLO = "{\"nombre\":\"P\",\"descripcion\":\"d\",\"tipoPruebaId\":1,"
            + "\"instruccionesRealizacion\":\"i\",\"requisitosSeguridad\":\"r\"}";

    @Test
    void cicloCompletoYErrores() throws Exception {
        try (ServidorDePrueba s = new ServidorDePrueba()) {
            ProtocolosPruebaServidorHttp.registrar(s.http, new ProtocolosPruebaServiceImpl(
                    new ProtocolosPruebaRepositorioMemoria(), id -> id == 1));
            String admin = "ADMINISTRADOR";

            assertEquals(403, s.pedir(null, "GET", "/protocolos", null).statusCode());
            assertEquals(403, s.pedir("MEDICO", "POST", "/protocolos", PROTOCOLO).statusCode());
            var creado = s.pedir(admin, "POST", "/protocolos", PROTOCOLO);
            assertEquals(201, creado.statusCode());
            String id = creado.body().replaceAll(".*\"id\":(\\d+).*", "$1");
            assertEquals(400, s.pedir(admin, "POST", "/protocolos", "{}").statusCode());
            assertEquals(404, s.pedir(admin, "POST", "/protocolos",
                    PROTOCOLO.replace("\"tipoPruebaId\":1", "\"tipoPruebaId\":9")).statusCode());
            assertTrue(s.pedir("MEDICO", "GET", "/protocolos?tipoPruebaId=1&activo=true", null)
                    .body().contains("\"nombre\":\"P\""));
            assertEquals(200, s.pedir(admin, "GET", "/protocolos/" + id, null).statusCode());
            assertEquals(200, s.pedir(admin, "PUT", "/protocolos/" + id, PROTOCOLO).statusCode());
            assertTrue(s.pedir(admin, "DELETE", "/protocolos/" + id, null)
                    .body().contains("\"activo\":false"));
            assertEquals(404, s.pedir(admin, "GET", "/protocolos/999", null).statusCode());
            assertEquals(404, s.pedir(admin, "PATCH", "/protocolos", null).statusCode());
        }
    }
}
