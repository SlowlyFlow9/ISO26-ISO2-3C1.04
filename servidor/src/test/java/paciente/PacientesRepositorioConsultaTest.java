package paciente;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PacientesRepositorioConsultaTest {

    private PacientesRepositorioMemoria repositorio;

    @BeforeEach
    void preparar() {
        repositorio = new PacientesRepositorioMemoria();
    }

    private Paciente guardarPaciente(boolean activo) {

        Paciente paciente = new Paciente();
        paciente.setNombre("Paciente de prueba");
        paciente.setActivo(activo);

        return repositorio.guardar(paciente);
    }

    @Test
    void devuelveListaVaciaSiNoHayPacientes() {

        assertTrue(repositorio.todos().isEmpty());
    }

    @Test
    void devuelvePacientesActivosEInactivos() {

        Paciente activo = guardarPaciente(true);
        Paciente inactivo = guardarPaciente(false);

        List<Paciente> resultado = repositorio.todos();

        assertEquals(2, resultado.size());
        assertTrue(resultado.contains(activo));
        assertTrue(resultado.contains(inactivo));
    }

    @Test
    void laListaNoPermiteAnadirPacientes() {

        guardarPaciente(true);

        List<Paciente> resultado = repositorio.todos();

        assertThrows(UnsupportedOperationException.class,
                () -> resultado.add(new Paciente()));

        assertEquals(1, repositorio.todos().size());
    }

    @Test
    void devuelveUnaNuevaListaEnCadaConsulta() {

        guardarPaciente(true);

        List<Paciente> primeraConsulta = repositorio.todos();

        guardarPaciente(false);

        assertEquals(1, primeraConsulta.size());
        assertEquals(2, repositorio.todos().size());
    }

    @Test
    void conservaPacientesDadosDeBaja() {

        Paciente paciente = guardarPaciente(true);

        paciente.setActivo(false);
        repositorio.guardar(paciente);

        assertEquals(1, repositorio.todos().size());
        assertFalse(repositorio.todos().get(0).isActivo());
    }
}