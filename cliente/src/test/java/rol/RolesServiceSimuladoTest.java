package rol;

import static org.junit.jupiter.api.Assertions.*;

import java.util.NoSuchElementException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

class RolesServiceSimuladoTest {

    private RolesServiceSimulado servicio;

    private final Usuario admin =
            new Usuario("admin", Rol.ADMINISTRADOR);

    private final Usuario medico =
            new Usuario("medico", Rol.MEDICO);

    @BeforeEach
    void preparar() {
        servicio = new RolesServiceSimulado();
    }

    @Test
    void contieneLosRolesBasicos() throws Exception {

        var roles = servicio.listar(admin);

        assertEquals(4, roles.size());
        assertTrue(roles.stream().allMatch(RolSistema::basico));
        assertTrue(roles.stream().allMatch(RolSistema::activo));
    }

    @Test
    void creaYConsultaRol() throws Exception {

        RolSistema rol = servicio.crear(admin,
                new DatosRol("Supervisor", "Descripción"));

        assertTrue(rol.activo());
        assertFalse(rol.basico());

        assertEquals("admin", rol.modificadoPor());
        assertNotNull(rol.fechaModificacion());

        assertEquals(rol,
                servicio.consultar(admin, rol.id()));
    }

    @Test
    void modificaRol() throws Exception {

        RolSistema original = servicio.crear(admin,
                new DatosRol("Supervisor", ""));

        RolSistema modificado = servicio.modificar(
                admin, original.id(),
                new DatosRol("Gestor", "Nueva descripción"));

        assertEquals(original.id(), modificado.id());
        assertEquals("Gestor", modificado.nombre());

        assertEquals("Nueva descripción",
                modificado.descripcion());

        assertEquals(5, servicio.listar(admin).size());
    }

    @Test
    void conservaNombreAlModificar() throws Exception {

        RolSistema rol = servicio.crear(admin,
                new DatosRol("Supervisor", ""));

        RolSistema modificado = servicio.modificar(
                admin, rol.id(),
                new DatosRol("Supervisor", "Nueva descripción"));

        assertEquals("Supervisor", modificado.nombre());
    }

    @Test
    void desactivaSinEliminar() throws Exception {

        RolSistema rol = servicio.crear(admin,
                new DatosRol("Supervisor", ""));

        servicio.desactivar(admin, rol.id());

        RolSistema desactivado = servicio.consultar(
                admin, rol.id());

        assertFalse(desactivado.activo());
        assertEquals(5, servicio.listar(admin).size());
    }

    @Test
    void desactivarDosVecesNoCambiaElRol() throws Exception {

        RolSistema rol = servicio.crear(admin,
                new DatosRol("Supervisor", ""));

        servicio.desactivar(admin, rol.id());

        RolSistema anterior = servicio.consultar(
                admin, rol.id());

        servicio.desactivar(admin, rol.id());

        assertEquals(anterior,
                servicio.consultar(admin, rol.id()));
    }

    @Test
    void rechazaNombresDuplicados() throws Exception {

        servicio.crear(admin,
                new DatosRol("Supervisor", ""));

        assertThrows(IllegalArgumentException.class,
                () -> servicio.crear(admin,
                        new DatosRol(" supervisor ", "")));
    }

    @Test
    void rechazaDuplicadoAlModificar() throws Exception {

        RolSistema rol = servicio.crear(admin,
                new DatosRol("Supervisor", ""));

        servicio.crear(admin, new DatosRol("Gestor", ""));

        assertThrows(IllegalArgumentException.class,
                () -> servicio.modificar(admin, rol.id(),
                        new DatosRol("Gestor", "")));
    }

    @Test
    void rechazaDuplicadoDeRolInactivo() throws Exception {

        RolSistema rol = servicio.crear(admin,
                new DatosRol("Supervisor", ""));

        servicio.desactivar(admin, rol.id());

        assertThrows(IllegalArgumentException.class,
                () -> servicio.crear(admin,
                        new DatosRol("Supervisor", "")));
    }

    @Test
    void protegeRolesBasicos() {

        assertThrows(IllegalArgumentException.class,
                () -> servicio.modificar(admin, 1,
                        new DatosRol("Otro", "")));

        assertThrows(IllegalArgumentException.class,
                () -> servicio.desactivar(admin, 1));
    }

    @Test
    void rechazaDatosInvalidos() {

        assertThrows(IllegalArgumentException.class,
                () -> servicio.crear(admin, null));

        assertThrows(IllegalArgumentException.class,
                () -> servicio.crear(admin,
                        new DatosRol("", "")));
    }

    @Test
    void rechazaRolesInexistentes() {

        assertThrows(NoSuchElementException.class,
                () -> servicio.consultar(admin, 999));

        assertThrows(NoSuchElementException.class,
                () -> servicio.modificar(admin, 999,
                        new DatosRol("Gestor", "")));

        assertThrows(NoSuchElementException.class,
                () -> servicio.desactivar(admin, 999));
    }

    @Test
    void rechazaUsuariosSinPermiso() {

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
    void rechazaUsuarioNuloOSinNombre() {

        assertThrows(SinPermisoException.class,
                () -> servicio.listar(null));

        assertThrows(SinPermisoException.class,
                () -> servicio.listar(
                        new Usuario(null, Rol.ADMINISTRADOR)));

        assertThrows(SinPermisoException.class,
                () -> servicio.listar(
                        new Usuario(" ", Rol.ADMINISTRADOR)));
    }
}