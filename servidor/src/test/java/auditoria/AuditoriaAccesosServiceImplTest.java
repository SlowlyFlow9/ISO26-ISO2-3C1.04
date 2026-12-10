package auditoria;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

class AuditoriaAccesosServiceImplTest {

    private static final LocalDateTime AHORA =
            LocalDateTime.of(2026, 12, 6, 20, 0);
    private final AccesosAuditoriaRepositorioMemoria repositorio =
            new AccesosAuditoriaRepositorioMemoria();
    private AuditoriaAccesosServiceImpl servicio;

    @BeforeEach
    void preparar() {
        servicio = new AuditoriaAccesosServiceImpl(
                repositorio,
                Clock.fixed(
                        Instant.parse("2026-12-06T20:00:00Z"),
                        ZoneOffset.UTC));
    }

    @Test
    void registraMetadatosConFechaDelServidor()
            throws Exception {
        servicio.registrar(
                " medico ",
                "MEDICO",
                "GET",
                "/informes",
                12L,
                ResultadoAcceso.PERMITIDO);

        AccesoClinico acceso = servicio.consultar(
                new Usuario("admin", Rol.ADMINISTRADOR)).get(0);
        assertEquals("medico", acceso.usuario());
        assertEquals("MEDICO", acceso.rol());
        assertEquals(AHORA, acceso.fechaHora());
        assertEquals("GET", acceso.operacion());
        assertEquals("/informes", acceso.recurso());
        assertEquals(12L, acceso.recursoId());
        assertEquals(ResultadoAcceso.PERMITIDO, acceso.resultado());
    }

    @Test
    void consultaSoloPermitidaAlAdministrador() {
        assertThrows(
                SinPermisoException.class,
                () -> servicio.consultar(
                        new Usuario("medico", Rol.MEDICO)));
        assertThrows(
                SinPermisoException.class,
                () -> servicio.consultar(null));
    }

    @Test
    void normalizaIdentidadDesconocidaYValidaMetadatos() {
        servicio.registrar(
                " ",
                null,
                "GET",
                "/citas",
                null,
                ResultadoAcceso.DENEGADO);

        AccesoClinico acceso = repositorio.listar().get(0);
        assertEquals("desconocido", acceso.usuario());
        assertEquals("DESCONOCIDO", acceso.rol());

        assertThrows(
                IllegalArgumentException.class,
                () -> servicio.registrar(
                        "medico",
                        "MEDICO",
                        "",
                        "/citas",
                        null,
                        ResultadoAcceso.PERMITIDO));
        assertThrows(
                IllegalArgumentException.class,
                () -> servicio.registrar(
                        "medico",
                        "MEDICO",
                        "GET",
                        "/citas",
                        0L,
                        ResultadoAcceso.PERMITIDO));
        assertThrows(
                IllegalArgumentException.class,
                () -> servicio.registrar(
                        "medico",
                        "MEDICO",
                        "GET",
                        "/citas",
                        null,
                        null));
    }
}
