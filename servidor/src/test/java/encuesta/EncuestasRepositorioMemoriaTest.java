package encuesta;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

class EncuestasRepositorioMemoriaTest {

    private final EncuestasRepositorioMemoria repositorio = new EncuestasRepositorioMemoria();

    private EncuestaSatisfaccion encuesta(long pacienteId, long citaId) {
        return new EncuestaSatisfaccion(null, pacienteId, citaId, 4, "Bien",
                LocalDateTime.of(2026, 12, 4, 10, 0));
    }

    @Test
    void guardarAsignaIdsConsecutivosYConservaLosDatos() {

        EncuestaSatisfaccion primera = repositorio.guardar(encuesta(10L, 1L));
        EncuestaSatisfaccion segunda = repositorio.guardar(encuesta(10L, 2L));

        assertEquals(1L, primera.id());
        assertEquals(2L, segunda.id());
        assertEquals(10L, primera.pacienteId());
        assertEquals(1L, primera.citaId());
        assertEquals(4, primera.puntuacion());
        assertEquals("Bien", primera.comentario());
    }

    @Test
    void guardarNuloLanzaError() {
        assertThrows(IllegalArgumentException.class, () -> repositorio.guardar(null));
    }

    @Test
    void existePorCitaSoloSiHayEncuestaDeEsaCita() {

        repositorio.guardar(encuesta(10L, 1L));

        assertTrue(repositorio.existePorCita(1L));
        assertFalse(repositorio.existePorCita(2L));
    }

    @Test
    void listarPorPacienteDevuelveSoloLasSuyas() {

        repositorio.guardar(encuesta(10L, 1L));
        repositorio.guardar(encuesta(11L, 2L));
        repositorio.guardar(encuesta(10L, 3L));

        assertEquals(2, repositorio.listarPorPaciente(10L).size());
        assertEquals(1, repositorio.listarPorPaciente(11L).size());
        assertTrue(repositorio.listarPorPaciente(99L).isEmpty());
    }
}
