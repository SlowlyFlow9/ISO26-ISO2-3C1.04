package integracion;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ValidadorSistemaHospitalarioTest {

    @Test
    void normalizaCamposValidos() {
        DatosSistemaHospitalario datos =
                ValidadorSistemaHospitalario.validar(
                        " Hospital ", " RIS ",
                        " https://ris.example.org/api ", false);

        assertEquals("Hospital", datos.nombre());
        assertEquals("RIS", datos.tipo());
        assertEquals("https://ris.example.org/api", datos.url());
        assertFalse(datos.activo());
    }

    @Test
    void exigeNombreTipoYUrl() {
        assertEquals("El nombre es obligatorio",
                assertThrows(IllegalArgumentException.class,
                        () -> ValidadorSistemaHospitalario.validar(
                                " ", "RIS",
                                "https://ris.example.org", true))
                        .getMessage());

        assertEquals("El tipo es obligatorio",
                assertThrows(IllegalArgumentException.class,
                        () -> ValidadorSistemaHospitalario.validar(
                                "Hospital", " ",
                                "https://ris.example.org", true))
                        .getMessage());

        assertEquals("La URL es obligatoria",
                assertThrows(IllegalArgumentException.class,
                        () -> ValidadorSistemaHospitalario.validar(
                                "Hospital", "RIS", " ", true))
                        .getMessage());
    }

    @Test
    void soloAceptaUrlAbsolutaHttpHttpsSinCredencialesNiQuery() {
        for (String url : java.util.List.of(
                "ftp://server.example.org",
                "/relative/path",
                "https:///missing-host",
                "not a url",
                "https://user:password@server.example.org",
                "https://server.example.org?token=secret",
                "https://server.example.org/#secret")) {
            assertThrows(IllegalArgumentException.class,
                    () -> ValidadorSistemaHospitalario.validar(
                            "Hospital", "RIS", url, true), url);
        }
    }
}
