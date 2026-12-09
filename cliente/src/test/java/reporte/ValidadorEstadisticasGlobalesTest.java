package reporte;

import org.junit.jupiter.api.Test;

import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

import static org.junit.jupiter.api.Assertions.*;

class ValidadorEstadisticasGlobalesTest {

    @Test
    void administradorPermitido() {

        Usuario usuario = new Usuario(
                "Administrador", Rol.ADMINISTRADOR);

        assertDoesNotThrow(() ->
                ValidadorEstadisticasGlobales
                        .comprobarPermiso(usuario));
    }

    @Test
    void medicoSinPermiso() {

        Usuario usuario = new Usuario(
                "Medico", Rol.MEDICO);

        assertThrows(SinPermisoException.class, () ->
                ValidadorEstadisticasGlobales
                        .comprobarPermiso(usuario));
    }

    @Test
    void administrativoSinPermiso() {

        Usuario usuario = new Usuario(
                "Administrativo",
                Rol.PERSONAL_ADMINISTRATIVO);

        assertThrows(SinPermisoException.class, () ->
                ValidadorEstadisticasGlobales
                        .comprobarPermiso(usuario));
    }

    @Test
    void pacienteSinPermiso() {

        Usuario usuario = new Usuario(
                "Paciente", Rol.PACIENTE);

        assertThrows(SinPermisoException.class, () ->
                ValidadorEstadisticasGlobales
                        .comprobarPermiso(usuario));
    }

    @Test
    void usuarioNulo() {

        assertThrows(SinPermisoException.class, () ->
                ValidadorEstadisticasGlobales
                        .comprobarPermiso(null));
    }

    @Test
    void rolNulo() {

        Usuario usuario = new Usuario("Usuario", null);

        assertThrows(SinPermisoException.class, () ->
                ValidadorEstadisticasGlobales
                        .comprobarPermiso(usuario));
    }

    @Test
    void nombreNulo() {

        Usuario usuario = new Usuario(
                null, Rol.ADMINISTRADOR);

        assertThrows(SinPermisoException.class, () ->
                ValidadorEstadisticasGlobales
                        .comprobarPermiso(usuario));
    }

    @Test
    void nombreVacio() {

        Usuario usuario = new Usuario(
                "", Rol.ADMINISTRADOR);

        assertThrows(SinPermisoException.class, () ->
                ValidadorEstadisticasGlobales
                        .comprobarPermiso(usuario));
    }

    @Test
    void nombreConEspacios() {

        Usuario usuario = new Usuario(
                "   ", Rol.ADMINISTRADOR);

        assertThrows(SinPermisoException.class, () ->
                ValidadorEstadisticasGlobales
                        .comprobarPermiso(usuario));
    }
}