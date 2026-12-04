package rol;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ValidadorRolTest {

    @Test
    void aceptaDatosValidos() {

        DatosRol datos = ValidadorRol.validar(
                "Supervisor", "Supervisión");

        assertEquals("Supervisor", datos.nombre());
        assertEquals("Supervisión", datos.descripcion());
    }

    @Test
    void eliminaEspaciosSobrantes() {

        DatosRol datos = ValidadorRol.validar(
                " Supervisor ", " Descripción ");

        assertEquals("Supervisor", datos.nombre());
        assertEquals("Descripción", datos.descripcion());
    }

    @Test
    void rechazaNombreVacio() {

        assertThrows(IllegalArgumentException.class,
                () -> ValidadorRol.validar(" ", ""));
    }

    @Test
    void rechazaNombreNulo() {

        assertThrows(IllegalArgumentException.class,
                () -> ValidadorRol.validar(null, ""));
    }

    @Test
    void descripcionEsOpcional() {

        DatosRol datos = ValidadorRol.validar(
                "Supervisor", null);

        assertEquals("", datos.descripcion());
    }
}