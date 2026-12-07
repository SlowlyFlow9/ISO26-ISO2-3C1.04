package integracion;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SistemasHospitalariosRepositorioMemoriaTest {

    private SistemasHospitalariosRepositorioMemoria repositorio;

    @BeforeEach
    void preparar() {
        repositorio = new SistemasHospitalariosRepositorioMemoria();
    }

    private SistemaHospitalario nuevoSistema(long id, String nombre) {
        return new SistemaHospitalario(
                id, nombre, "RIS",
                "https://hospital.example.org", true);
    }

    @Test
    void empiezaVacio() {
        assertTrue(repositorio.todos().isEmpty());
    }

    @Test
    void guardarAsignaIdYPermiteConsultar() {
        SistemaHospitalario guardado =
                repositorio.guardar(nuevoSistema(0, "Hospital"));

        assertTrue(guardado.id() > 0);
        assertEquals(guardado,
                repositorio.buscarPorId(guardado.id()).orElseThrow());
    }

    @Test
    void idsSonUnicosYSeMantieneElOrdenDeInsercion() {
        SistemaHospitalario primero =
                repositorio.guardar(nuevoSistema(0, "Primero"));
        SistemaHospitalario segundo =
                repositorio.guardar(nuevoSistema(0, "Segundo"));

        assertNotEquals(primero.id(), segundo.id());
        assertEquals(java.util.List.of(primero, segundo),
                repositorio.todos());
    }

    @Test
    void guardarConIdActualizaSinDuplicar() {
        SistemaHospitalario original =
                repositorio.guardar(nuevoSistema(0, "Hospital"));
        SistemaHospitalario modificado = new SistemaHospitalario(
                original.id(), "Hospital actualizado", "HIS",
                "http://his.example.org", false);

        repositorio.guardar(modificado);

        assertEquals(java.util.List.of(modificado), repositorio.todos());
    }

    @Test
    void listadoEsUnaCopiaModificableSinAfectarRepositorio() {
        repositorio.guardar(nuevoSistema(0, "Hospital"));

        repositorio.todos().clear();

        assertEquals(1, repositorio.todos().size());
    }

    @Test
    void idExplicitoAvanzaElSiguienteId() {
        repositorio.guardar(nuevoSistema(8, "Existente"));

        SistemaHospitalario siguiente =
                repositorio.guardar(nuevoSistema(0, "Nuevo"));

        assertEquals(9, siguiente.id());
    }

    @Test
    void rechazaSistemaNuloOConIdNegativo() {
        assertThrows(IllegalArgumentException.class,
                () -> repositorio.guardar(null));
        assertThrows(IllegalArgumentException.class,
                () -> repositorio.guardar(nuevoSistema(-1, "Inválido")));
    }
}
