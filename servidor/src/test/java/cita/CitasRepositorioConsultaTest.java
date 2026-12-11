package cita;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CitasRepositorioConsultaTest {

    private CitasRepositorioMemoria repositorio;

    @BeforeEach
    void preparar() {

        repositorio = new CitasRepositorioMemoria();
    }

    @Test
    void devuelveTodasLasCitas() {

        Cita primera = new Cita();
        primera.setEstado(EstadoCita.CANCELADA);

        Cita segunda = new Cita();
        segunda.setEstado(EstadoCita.PROGRAMADA);

        repositorio.guardar(primera);
        repositorio.guardar(segunda);

        List<Cita> citas = repositorio.todas();

        assertEquals(2, citas.size());
        assertEquals(EstadoCita.CANCELADA,
                citas.get(0).getEstado());

        assertEquals(EstadoCita.PROGRAMADA,
                citas.get(1).getEstado());
    }

    @Test
    void devuelveListaVacia() {

        assertTrue(repositorio.todas().isEmpty());
    }

    @Test
    void devuelveCopiasDeLasCitas() {

        Cita cita = new Cita();
        cita.setEstado(EstadoCita.CANCELADA);

        repositorio.guardar(cita);

        List<Cita> consulta = repositorio.todas();

        consulta.get(0).setEstado(
                EstadoCita.PROGRAMADA);

        Cita original = repositorio.buscarPorId(
                cita.getId()).orElseThrow();

        assertEquals(EstadoCita.CANCELADA,
                original.getEstado());
    }

    @Test
    void listaDeCitasEsInmutable() {

        repositorio.guardar(new Cita());

        List<Cita> citas = repositorio.todas();

        assertThrows(
                UnsupportedOperationException.class,
                () -> citas.clear());
    }
}