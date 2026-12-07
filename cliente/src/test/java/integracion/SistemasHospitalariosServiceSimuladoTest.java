package integracion;

import static org.junit.jupiter.api.Assertions.*;

import java.util.NoSuchElementException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

class SistemasHospitalariosServiceSimuladoTest {

    private SistemasHospitalariosServiceSimulado servicio;
    private final Usuario admin =
            new Usuario("admin", Rol.ADMINISTRADOR);
    private final Usuario medico =
            new Usuario("medico", Rol.MEDICO);

    @BeforeEach
    void preparar() {
        servicio = new SistemasHospitalariosServiceSimulado();
    }

    @Test
    void listaDatosDeEjemplo() throws Exception {
        var sistemas = servicio.listar(admin);

        assertEquals(2, sistemas.size());
        assertEquals("HIS", sistemas.get(0).tipo());
        assertEquals("RIS", sistemas.get(1).tipo());
    }

    @Test
    void creaSistemaActivo() throws Exception {
        SistemaHospitalario creado = servicio.crear(
                admin,
                new DatosSistemaHospitalario(
                        "PACS nuevo", "PACS",
                        "https://pacs.example.org", false));

        assertEquals(3, creado.id());
        assertTrue(creado.activo());
        assertEquals(3, servicio.listar(admin).size());
    }

    @Test
    void modificaDatosYDesactivaSistema() throws Exception {
        SistemaHospitalario original =
                servicio.listar(admin).get(0);

        SistemaHospitalario modificado = servicio.modificar(
                admin, original.id(),
                new DatosSistemaHospitalario(
                        "HIS nuevo", "HIS",
                        "https://his.example.org", false));

        assertEquals(original.id(), modificado.id());
        assertFalse(modificado.activo());
        assertFalse(servicio.listar(admin).get(0).activo());
    }

    @Test
    void rechazaDatosInvalidos() {
        assertThrows(IllegalArgumentException.class,
                () -> servicio.crear(admin, null));
        assertThrows(IllegalArgumentException.class,
                () -> servicio.crear(admin,
                        new DatosSistemaHospitalario(
                                "PACS", "PACS",
                                "ftp://pacs.example.org", true)));
    }

    @Test
    void rechazaSistemaInexistente() {
        assertThrows(NoSuchElementException.class,
                () -> servicio.modificar(
                        admin, 999,
                        new DatosSistemaHospitalario(
                                "PACS", "PACS",
                                "https://pacs.example.org", true)));
    }

    @Test
    void exigeAdministrador() {
        assertThrows(SinPermisoException.class,
                () -> servicio.listar(medico));
        assertThrows(SinPermisoException.class,
                () -> servicio.crear(medico,
                        new DatosSistemaHospitalario(
                                "PACS", "PACS",
                                "https://pacs.example.org", true)));
        assertThrows(SinPermisoException.class,
                () -> servicio.listar(null));
    }
}
