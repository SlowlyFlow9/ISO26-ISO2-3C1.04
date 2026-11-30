package incidencia;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

class IncidenciasPacienteRepositorioMemoriaTest {

    private final IncidenciasPacienteRepositorioMemoria repositorio =
            new IncidenciasPacienteRepositorioMemoria();

    private IncidenciaPaciente crear(String texto) {
        return new IncidenciaPaciente(
                null, 10L, texto,
                LocalDateTime.of(2026, 11, 28, 18, 0),
                null);
    }

    @Test
    void guardaConIdentificador() {

        var incidencia = repositorio.guardar(
                crear("Problema con una prueba"));

        assertEquals(1L, incidencia.id());
        assertEquals(10L, incidencia.pacienteId());
        assertEquals("Problema con una prueba",
                incidencia.descripcion());

        assertEquals(incidencia,
                repositorio.buscarPorId(1L).orElseThrow());
    }

    @Test
    void noSobrescribeIncidencias() {

        var primera = repositorio.guardar(crear("Primera"));
        var segunda = repositorio.guardar(crear("Segunda"));

        assertNotEquals(primera.id(), segunda.id());
        assertEquals("Primera",
                repositorio.buscarPorId(
                        primera.id()).orElseThrow().descripcion());
        assertEquals("Segunda",
                repositorio.buscarPorId(
                        segunda.id()).orElseThrow().descripcion());
    }

    @Test
    void rechazaIncidenciaNula() {

        assertThrows(IllegalArgumentException.class,
                () -> repositorio.guardar(null));

        assertTrue(repositorio.buscarPorId(999L).isEmpty());
    }
}
