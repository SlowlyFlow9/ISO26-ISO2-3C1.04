package integracion;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import paciente.DatosInvalidosException;
import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

class SistemasHospitalariosServiceImplTest {

    private SistemasHospitalariosRepositorioMemoria repositorio;
    private SistemasHospitalariosService servicio;

    private final Usuario admin =
            new Usuario("admin", Rol.ADMINISTRADOR);
    private final Usuario otroAdmin =
            new Usuario("otroAdmin", Rol.ADMINISTRADOR);
    private final Usuario medico =
            new Usuario("medico", Rol.MEDICO);

    @BeforeEach
    void preparar() {
        repositorio = new SistemasHospitalariosRepositorioMemoria();
        servicio = new SistemasHospitalariosServiceImpl(repositorio);
    }

    private DatosSistemaHospitalario datos(
            String nombre, String tipo, String url) {
        return new DatosSistemaHospitalario(
                nombre, tipo, url, true);
    }

    @Test
    void administradorListaCatalogoVacio() throws Exception {
        assertTrue(servicio.listar(admin).isEmpty());
    }

    @Test
    void creaSistemaActivoNormalizandoCampos() throws Exception {
        SistemaHospitalario creado = servicio.crear(admin,
                datos("  Hospital Central ", " RIS ",
                        " https://hospital.example.org/api "));

        assertTrue(creado.id() > 0);
        assertEquals("Hospital Central", creado.nombre());
        assertEquals("RIS", creado.tipo());
        assertEquals("https://hospital.example.org/api", creado.url());
        assertTrue(creado.activo());
        assertEquals(java.util.List.of(creado), servicio.listar(admin));
    }

    @Test
    void permiteTiposDeSistemaYProtocolosHttpYHttps()
            throws Exception {
        assertEquals("HIS", servicio.crear(admin,
                datos("Sistema 1", "HIS",
                        "http://his.example.org")).tipo());
        assertEquals("PACS", servicio.crear(admin,
                datos("Sistema 2", "PACS",
                        "https://pacs.example.org")).tipo());
    }

    @Test
    void modificaDatosYEstadoSinCrearOtroRegistro()
            throws Exception {
        SistemaHospitalario creado = servicio.crear(admin,
                datos("Hospital", "RIS",
                        "https://ris.example.org"));
        DatosSistemaHospitalario cambios =
                new DatosSistemaHospitalario(
                        "Hospital actualizado", "HIS",
                        "http://his.example.org", false);

        SistemaHospitalario modificado = servicio.modificar(
                otroAdmin, creado.id(), cambios);

        assertEquals(creado.id(), modificado.id());
        assertEquals("Hospital actualizado", modificado.nombre());
        assertEquals("HIS", modificado.tipo());
        assertFalse(modificado.activo());
        assertEquals(1, servicio.listar(admin).size());
    }

    @Test
    void rechazaDatosNulosOVacios() {
        assertThrows(DatosInvalidosException.class,
                () -> servicio.crear(admin, null));
        assertThrows(DatosInvalidosException.class,
                () -> servicio.crear(admin, datos(
                        " ", "RIS", "https://ris.example.org")));
        assertThrows(DatosInvalidosException.class,
                () -> servicio.crear(admin, datos(
                        "Hospital", null, "https://ris.example.org")));
        assertThrows(DatosInvalidosException.class,
                () -> servicio.crear(admin, datos(
                        "Hospital", "RIS", " ")));
    }

    @Test
    void rechazaUrlSinEsquemaHttpHttpsOHost() {
        for (String url : java.util.List.of(
                "ftp://server.example.org",
                "/relative/path",
                "https:///missing-host",
                "not a url",
                "https://user:password@server.example.org",
                "https://server.example.org?token=secret",
                "https://server.example.org/#secret")) {
            assertThrows(DatosInvalidosException.class,
                    () -> servicio.crear(admin,
                            datos("Hospital", "RIS", url)), url);
        }
    }

    @Test
    void rechazaModificarSistemaInexistente() {
        assertThrows(SistemaHospitalarioNoEncontradoException.class,
                () -> servicio.modificar(admin, 42,
                        datos("Hospital", "RIS",
                                "https://ris.example.org")));
    }

    @Test
    void exigeAdministradorParaTodasLasOperaciones() {
        assertThrows(SinPermisoException.class,
                () -> servicio.listar(medico));
        assertThrows(SinPermisoException.class,
                () -> servicio.crear(medico,
                        datos("Hospital", "RIS",
                                "https://ris.example.org")));
        assertThrows(SinPermisoException.class,
                () -> servicio.modificar(medico, 1,
                        datos("Hospital", "RIS",
                                "https://ris.example.org")));
        assertThrows(SinPermisoException.class,
                () -> servicio.listar(null));
    }

    @Test
    void constructorRechazaRepositorioNulo() {
        assertThrows(IllegalArgumentException.class,
                () -> new SistemasHospitalariosServiceImpl(null));
    }
}
