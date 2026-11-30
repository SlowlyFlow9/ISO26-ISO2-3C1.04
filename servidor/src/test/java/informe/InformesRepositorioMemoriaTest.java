package informe;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * CU15 y CU16 - Servidor: informes de pruebas en memoria (D-024 y D-049).
 *
 * Casos: asignación de ids (id 0 nuevo, id positivo se respeta, id negativo no válido: valores
 * límite -1, 0 y 1), búsquedas por id y por solicitud, y listado por paciente ordenado del más
 * reciente al más antiguo (conjetura de errores: misma fecha y fecha nula).
 */
class InformesRepositorioMemoriaTest {

    private static final LocalDateTime FECHA = LocalDateTime.of(2026, 11, 30, 10, 0);

    private InformesRepositorioMemoria repositorio;

    @BeforeEach
    void setUp() {
        repositorio = new InformesRepositorioMemoria();
    }

    private static InformePrueba informe(long id, long solicitudId, long pacienteId, LocalDateTime fecha) {
        return new InformePrueba(id, solicitudId, pacienteId, 1, "Hallazgos", "Conclusión", null, "drlopez", fecha);
    }

    private List<Long> idsDelPaciente(long pacienteId) {
        return repositorio.listarPorPaciente(pacienteId).stream().map(InformePrueba::id).toList();
    }

    // ---- Guardar ----

    @Test
    @DisplayName("Un informe con id 0 recibe un id nuevo y consecutivo")
    void asignaIds() {
        // Ejecutar
        InformePrueba primero = repositorio.guardar(informe(0, 1, 10, FECHA));
        InformePrueba segundo = repositorio.guardar(informe(0, 2, 10, FECHA));
        // Comprobar
        assertAll(
                () -> assertEquals(1, primero.id()),
                () -> assertEquals(2, segundo.id()),
                () -> assertEquals(1, primero.solicitudId()));
    }

    @Test
    @DisplayName("Un id positivo se respeta y el siguiente id continúa a partir de él")
    void respetaIdPositivo() {
        // Ejecutar
        InformePrueba conId = repositorio.guardar(informe(7, 1, 10, FECHA));
        InformePrueba nuevo = repositorio.guardar(informe(0, 2, 10, FECHA));
        // Comprobar
        assertAll(
                () -> assertEquals(7, conId.id()),
                () -> assertEquals(8, nuevo.id()));
    }

    @Test
    @DisplayName("conId devuelve una copia con otro id y el resto de datos iguales")
    void conIdCopia() {
        // Preparar
        InformePrueba original = informe(0, 3, 30, FECHA);
        // Ejecutar
        InformePrueba copia = original.conId(5);
        // Comprobar
        assertAll(
                () -> assertNotSame(original, copia),
                () -> assertEquals(5, copia.id()),
                () -> assertEquals(original, copia.conId(0)));
    }

    @Test
    @DisplayName("Un informe nulo no se puede guardar")
    void informeNulo() {
        // Ejecutar
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> repositorio.guardar(null));
        // Comprobar
        assertEquals("El informe no puede ser nulo", e.getMessage());
    }

    @ParameterizedTest(name = "id {0} no es válido")
    @ValueSource(longs = {-1, -100})
    @DisplayName("Un id negativo no se puede guardar (valor límite -1)")
    void idNegativo(long id) {
        // Ejecutar
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> repositorio.guardar(informe(id, 1, 10, FECHA)));
        // Comprobar
        assertAll(
                () -> assertEquals("El identificador no puede ser negativo", e.getMessage()),
                () -> assertTrue(repositorio.listarPorPaciente(10).isEmpty()));
    }

    // ---- Buscar ----

    @Test
    @DisplayName("Se busca un informe por su id y por su solicitud")
    void buscar() {
        // Preparar
        InformePrueba guardado = repositorio.guardar(informe(0, 4, 40, FECHA));
        // Ejecutar y comprobar
        assertAll(
                () -> assertEquals(guardado, repositorio.buscarPorId(guardado.id()).orElseThrow()),
                () -> assertEquals(guardado, repositorio.buscarPorSolicitud(4).orElseThrow()),
                () -> assertTrue(repositorio.buscarPorId(99).isEmpty()),
                () -> assertTrue(repositorio.buscarPorSolicitud(99).isEmpty()));
    }

    // ---- Listar por paciente (CU16) ----

    @Test
    @DisplayName("Los informes de un paciente salen del más reciente al más antiguo")
    void listarPorPaciente() {
        // Preparar
        repositorio.guardar(informe(0, 1, 10, FECHA.minusDays(2)));
        repositorio.guardar(informe(0, 2, 20, FECHA));
        repositorio.guardar(informe(0, 3, 10, FECHA));
        repositorio.guardar(informe(0, 4, 10, FECHA.minusDays(5)));
        // Ejecutar y comprobar
        assertAll(
                () -> assertEquals(List.of(3L, 1L, 4L), idsDelPaciente(10)),
                () -> assertEquals(List.of(2L), idsDelPaciente(20)),
                () -> assertTrue(repositorio.listarPorPaciente(99).isEmpty()));
    }

    @Test
    @DisplayName("Con la misma fecha va primero el de mayor id y los que no tienen fecha van al final")
    void mismaFechaYSinFecha() {
        // Preparar
        repositorio.guardar(informe(0, 1, 10, null));
        repositorio.guardar(informe(0, 2, 10, FECHA));
        repositorio.guardar(informe(0, 3, 10, FECHA));
        // Ejecutar y comprobar
        assertEquals(List.of(3L, 2L, 1L), idsDelPaciente(10));
    }
}
