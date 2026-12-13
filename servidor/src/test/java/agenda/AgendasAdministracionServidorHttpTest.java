package agenda;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import paciente.ServidorDePrueba;

class AgendasAdministracionServidorHttpTest {

    private static final String AGENDA = "{\"medicoId\":2,\"fecha\":\"2027-01-10\","
            + "\"horaInicio\":\"09:00\",\"horaFin\":\"12:00\",\"activo\":true}";

    @Test
    void cicloCompletoYErrores() throws Exception {
        try (ServidorDePrueba s = new ServidorDePrueba()) {
            AgendasAdministracionServidorHttp.registrar(
                    s.http, new AgendasServiceImpl(new AgendasRepositorioMemoria()));
            String pa = "PERSONAL_ADMINISTRATIVO";

            assertEquals(403, s.pedir("MEDICO", "GET", "/agendas-medicas", null).statusCode());
            var creada = s.pedir(pa, "POST", "/agendas-medicas", AGENDA);
            assertEquals(201, creada.statusCode());
            String id = creada.body().replaceAll(".*\"id\":(\\d+).*", "$1");
            assertEquals(400, s.pedir(pa, "POST", "/agendas-medicas", "{}").statusCode());
            assertTrue(s.pedir(pa, "GET",
                    "/agendas-medicas?medicoId=2&fecha=2027-01-10&activo=true", null)
                    .body().contains("2027-01-10"));
            assertEquals(200, s.pedir(pa, "GET", "/agendas-medicas/" + id, null).statusCode());
            assertEquals(200, s.pedir(pa, "PUT", "/agendas-medicas/" + id, AGENDA).statusCode());
            assertEquals(200, s.pedir(pa, "DELETE", "/agendas-medicas/" + id, null).statusCode());
            assertEquals(404, s.pedir(pa, "GET", "/agendas-medicas/999", null).statusCode());
            assertEquals(400, s.pedir(pa, "GET", "/agendas-medicas?fecha=mal", null).statusCode());
            assertEquals(404, s.pedir(pa, "PATCH", "/agendas-medicas", null).statusCode());
        }
    }
}
