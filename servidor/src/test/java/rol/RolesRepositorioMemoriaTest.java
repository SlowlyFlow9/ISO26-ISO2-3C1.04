package rol;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDateTime;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class RolesRepositorioMemoriaTest {

    private RolesRepositorioMemoria repositorio;

    @BeforeEach
    void preparar() {
        repositorio = new RolesRepositorioMemoria();
    }

    private RolSistema nuevoRol(String nombre) {
        return new RolSistema(
                0, nombre, "Descripción",
                true, false, "admin",
                LocalDateTime.now());
    }

    @Test
    void contieneLosCuatroRolesBasicos() {

        assertEquals(4, repositorio.todos().size());

        assertTrue(repositorio.buscarPorNombre("PACIENTE")
                .orElseThrow().basico());

        assertTrue(repositorio.buscarPorNombre("MEDICO")
                .orElseThrow().basico());

        assertTrue(repositorio.buscarPorNombre("PERSONAL_ADMINISTRATIVO")
                .orElseThrow().basico());

        assertTrue(repositorio.buscarPorNombre("ADMINISTRADOR")
                .orElseThrow().basico());

        assertTrue(repositorio.todos().stream()
                .allMatch(RolSistema::activo));
    }

    @Test
    void guardarAsignaIdentificador() {

        RolSistema rol = repositorio.guardar(
                nuevoRol("Supervisor"));

        assertTrue(rol.id() > 0);

        assertEquals(rol, repositorio.buscarPorId(
                rol.id()).orElseThrow());
    }

    @Test
    void asignaIdentificadoresDiferentes() {

        RolSistema primero = repositorio.guardar(
                nuevoRol("Supervisor"));

        RolSistema segundo = repositorio.guardar(
                nuevoRol("Gestor"));

        assertNotEquals(primero.id(), segundo.id());
    }

    @Test
    void buscaNombreSinDistinguirMayusculas() {

        RolSistema rol = repositorio.guardar(
                nuevoRol("Supervisor"));

        assertEquals(rol, repositorio
                .buscarPorNombre(" supervisor ")
                .orElseThrow());
    }

    @Test
    void devuelveVacioSiNoExiste() {

        assertTrue(repositorio.buscarPorId(999).isEmpty());

        assertTrue(repositorio
                .buscarPorNombre("Inexistente").isEmpty());
    }

    @Test
    void actualizaUnRolExistente() {

        RolSistema rol = repositorio.guardar(
                nuevoRol("Supervisor"));

        RolSistema modificado = rol.conDatos(
                "Gestor", "Nueva descripción",
                "admin", LocalDateTime.now());

        repositorio.guardar(modificado);

        assertEquals(5, repositorio.todos().size());

        assertEquals(modificado, repositorio
                .buscarPorId(rol.id()).orElseThrow());
    }

    @Test
    void listadoNoModificaElRepositorio() {

        repositorio.todos().clear();

        assertEquals(4, repositorio.todos().size());
    }

    @Test
    void rechazaRolNulo() {

        assertThrows(IllegalArgumentException.class,
                () -> repositorio.guardar(null));
    }

    @Test
    void rechazaIdentificadorNegativo() {

        RolSistema rol = nuevoRol("Supervisor").conId(-1);

        assertThrows(IllegalArgumentException.class,
                () -> repositorio.guardar(rol));
    }
}