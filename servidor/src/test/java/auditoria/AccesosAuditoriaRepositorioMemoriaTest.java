package auditoria;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

class AccesosAuditoriaRepositorioMemoriaTest {

    @Test
    void asignaIdsYListaLosAccesosMasRecientesPrimero() {
        AccesosAuditoriaRepositorioMemoria repositorio =
                new AccesosAuditoriaRepositorioMemoria();
        LocalDateTime anterior =
                LocalDateTime.of(2026, 12, 6, 9, 0);
        LocalDateTime posterior =
                LocalDateTime.of(2026, 12, 6, 10, 0);

        AccesoClinico primero = repositorio.guardar(
                acceso(anterior, "GET", ResultadoAcceso.PERMITIDO));
        AccesoClinico segundo = repositorio.guardar(
                acceso(posterior, "GET", ResultadoAcceso.DENEGADO));

        assertEquals(1, primero.id());
        assertEquals(2, segundo.id());
        assertEquals(2, repositorio.listar().get(0).id());
        assertEquals(1, repositorio.listar().get(1).id());
    }

    @Test
    void noPermiteGuardarUnAccesoNulo() {
        AccesosAuditoriaRepositorioMemoria repositorio =
                new AccesosAuditoriaRepositorioMemoria();

        assertThrows(
                IllegalArgumentException.class,
                () -> repositorio.guardar(null));
    }

    private static AccesoClinico acceso(
            LocalDateTime fechaHora,
            String operacion,
            ResultadoAcceso resultado) {
        return new AccesoClinico(
                0,
                "medico",
                "MEDICO",
                fechaHora,
                operacion,
                "/citas",
                7L,
                resultado);
    }
}
