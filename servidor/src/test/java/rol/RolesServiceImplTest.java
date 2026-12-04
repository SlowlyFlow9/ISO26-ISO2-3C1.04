package rol;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import paciente.DatosInvalidosException;
import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

class RolesServiceImplTest {

    private RolesRepositorioMemoria repositorio;
    private RolesService servicio;

    private final Usuario admin =
            new Usuario("admin", Rol.ADMINISTRADOR);

    private final Usuario otroAdmin =
            new Usuario("otroAdmin", Rol.ADMINISTRADOR);

    private final Usuario medico =
            new Usuario("medico", Rol.MEDICO);

    @BeforeEach
    void preparar() {

        repositorio = new RolesRepositorioMemoria();
        servicio = new RolesServiceImpl(repositorio);
    }

    @Test
    void administradorPuedeListarRoles() throws Exception {

        assertEquals(4, servicio.listar(admin).size());
    }

    @Test
    void administradorPuedeConsultarRol() throws Exception {

        RolSistema rol = servicio.listar(admin).get(0);

        assertEquals(rol, servicio.consultar(admin, rol.id()));
    }

    @Test
    void creaRolActivo() throws Exception {

        RolSistema rol = servicio.crear(admin,
                new DatosRol("Supervisor", "Supervisión"));

        assertTrue(rol.id() > 0);
        assertTrue(rol.activo());
        assertFalse(rol.basico());

        assertEquals("Supervisor", rol.nombre());
        assertEquals("admin", rol.modificadoPor());
        assertNotNull(rol.fechaModificacion());

        assertEquals(5, servicio.listar(admin).size());
    }

    @Test
    void eliminaEspaciosDelNombreYDescripcion()
            throws Exception {

        RolSistema rol = servicio.crear(admin,
                new DatosRol(" Supervisor ", " Descripción "));

        assertEquals("Supervisor", rol.nombre());
        assertEquals("Descripción", rol.descripcion());
    }

    @Test
    void descripcionEsOpcional() throws Exception {

        RolSistema rol = servicio.crear(admin,
                new DatosRol("Supervisor", null));

        assertEquals("", rol.descripcion());
    }

    @Test
    void rechazaNombreVacio() {

        assertThrows(DatosInvalidosException.class,
                () -> servicio.crear(admin,
                        new DatosRol(" ", "")));
    }

    @Test
    void rechazaNombreNulo() {

        assertThrows(DatosInvalidosException.class,
                () -> servicio.crear(admin,
                        new DatosRol(null, "")));
    }

    @Test
    void rechazaDatosNulos() {

        assertThrows(DatosInvalidosException.class,
                () -> servicio.crear(admin, null));
    }

    @Test
    void rechazaNombreDuplicado() throws Exception {

        servicio.crear(admin,
                new DatosRol("Supervisor", ""));

        assertThrows(RolDuplicadoException.class,
                () -> servicio.crear(admin,
                        new DatosRol(" supervisor ", "")));
    }

    @Test
    void noPermiteDuplicarRolBasico() {

        assertThrows(RolDuplicadoException.class,
                () -> servicio.crear(admin,
                        new DatosRol("administrador", "")));
    }

    @Test
    void permiteModificarRolPersonalizado()
            throws Exception {

        RolSistema original = servicio.crear(admin,
                new DatosRol("Supervisor", ""));

        RolSistema modificado = servicio.modificar(
                otroAdmin, original.id(),
                new DatosRol("Gestor", "Nueva descripción"));

        assertEquals(original.id(), modificado.id());
        assertEquals("Gestor", modificado.nombre());
        assertEquals("otroAdmin", modificado.modificadoPor());
        assertTrue(modificado.activo());
    }

    @Test
    void permiteConservarElNombreAlModificar()
            throws Exception {

        RolSistema original = servicio.crear(admin,
                new DatosRol("Supervisor", ""));

        RolSistema modificado = servicio.modificar(
                admin, original.id(),
                new DatosRol("Supervisor", "Nueva descripción"));

        assertEquals("Supervisor", modificado.nombre());
        assertEquals("Nueva descripción", modificado.descripcion());
    }

    @Test
    void rechazaNombreDuplicadoAlModificar()
            throws Exception {

        RolSistema original = servicio.crear(admin,
                new DatosRol("Supervisor", ""));

        servicio.crear(admin, new DatosRol("Gestor", ""));

        assertThrows(RolDuplicadoException.class,
                () -> servicio.modificar(
                        admin, original.id(),
                        new DatosRol("Gestor", "")));
    }

    @Test
    void protegeLosRolesBasicos() {

        for (RolSistema rol : repositorio.todos()) {

            assertThrows(RolProtegidoException.class,
                    () -> servicio.modificar(
                            admin, rol.id(),
                            new DatosRol("Nuevo", "")));

            assertThrows(RolProtegidoException.class,
                    () -> servicio.desactivar(admin, rol.id()));
        }
    }

    @Test
    void desactivaSinEliminarRol() throws Exception {

        RolSistema rol = servicio.crear(admin,
                new DatosRol("Supervisor", ""));

        servicio.desactivar(otroAdmin, rol.id());

        RolSistema desactivado = servicio.consultar(
                admin, rol.id());

        assertFalse(desactivado.activo());
        assertEquals("otroAdmin", desactivado.modificadoPor());
        assertEquals(5, servicio.listar(admin).size());
    }

    @Test
    void desactivarDosVecesNoModificaElRol()
            throws Exception {

        RolSistema rol = servicio.crear(admin,
                new DatosRol("Supervisor", ""));

        servicio.desactivar(admin, rol.id());

        RolSistema anterior = servicio.consultar(
                admin, rol.id());

        servicio.desactivar(otroAdmin, rol.id());

        assertEquals(anterior,
                servicio.consultar(admin, rol.id()));
    }

    @Test
    void noPermiteReutilizarNombreDeRolInactivo()
            throws Exception {

        RolSistema rol = servicio.crear(admin,
                new DatosRol("Supervisor", ""));

        servicio.desactivar(admin, rol.id());

        assertThrows(RolDuplicadoException.class,
                () -> servicio.crear(admin,
                        new DatosRol("Supervisor", "")));
    }

    @Test
    void rechazaRolesInexistentes() {

        assertThrows(RolNoEncontradoException.class,
                () -> servicio.consultar(admin, 999));

        assertThrows(RolNoEncontradoException.class,
                () -> servicio.modificar(admin, 999,
                        new DatosRol("Gestor", "")));

        assertThrows(RolNoEncontradoException.class,
                () -> servicio.desactivar(admin, 999));
    }

    @Test
    void medicoNoTienePermiso() {

        assertThrows(SinPermisoException.class,
                () -> servicio.listar(medico));

        assertThrows(SinPermisoException.class,
                () -> servicio.consultar(medico, 1));

        assertThrows(SinPermisoException.class,
                () -> servicio.crear(medico,
                        new DatosRol("Gestor", "")));

        assertThrows(SinPermisoException.class,
                () -> servicio.modificar(medico, 1,
                        new DatosRol("Gestor", "")));

        assertThrows(SinPermisoException.class,
                () -> servicio.desactivar(medico, 1));
    }

    @Test
    void usuarioNuloNoTienePermiso() {

        assertThrows(SinPermisoException.class,
                () -> servicio.listar(null));
    }
}