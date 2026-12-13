package tipoprueba;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import paciente.ServidorDePrueba;

class TiposPruebaServidorHttpTest {

    private static final String TIPO =
            "{\"nombre\":\"TAC\",\"duracionEstimada\":20,\"requierePreparacion\":false}";

    @Test
    void cicloCompletoYErrores() throws Exception {
        try (ServidorDePrueba s = new ServidorDePrueba()) {
            TiposPruebaServidorHttp.registrar(s.http, new RepositorioTiposPruebaMemoria(),
                    id -> 2, new RegistroAuditoriaMemoria());
            String admin = "ADMINISTRADOR";

            assertEquals(403, s.pedir(null, "GET", "/tipos-prueba", null).statusCode());
            assertEquals(403, s.pedir("MEDICO", "POST", "/tipos-prueba", TIPO).statusCode());
            var creado = s.pedir(admin, "POST", "/tipos-prueba", TIPO);
            assertEquals(201, creado.statusCode());
            String id = creado.body().replaceAll(".*\"id\":(\\d+).*", "$1");
            assertEquals(409, s.pedir(admin, "POST", "/tipos-prueba", TIPO).statusCode());
            assertEquals(400, s.pedir(admin, "POST", "/tipos-prueba", "{}").statusCode());
            assertTrue(s.pedir("PERSONAL_ADMINISTRATIVO", "GET",
                    "/tipos-prueba?estado=ACTIVOS&texto=ta", null).body().contains("TAC"));
            assertEquals(200, s.pedir(admin, "PUT", "/tipos-prueba/" + id, TIPO).statusCode());
            assertEquals("2", s.pedir(admin, "GET", "/tipos-prueba/" + id + "/pendientes", null).body());
            assertEquals(409, s.pedir(admin, "DELETE", "/tipos-prueba/" + id, null).statusCode());
            assertTrue(s.pedir(admin, "DELETE", "/tipos-prueba/" + id + "?confirmado=true", null)
                    .body().contains("\"activo\":false"));
            assertEquals(404, s.pedir(admin, "GET", "/tipos-prueba/999", null).statusCode());
            assertEquals(404, s.pedir("PACIENTE", "PATCH", "/tipos-prueba", null).statusCode());
        }
    }
}
