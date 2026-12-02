package informe;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static soporte.Dialogos.campo;
import static soporte.Dialogos.consultar;
import static soporte.Dialogos.enEdt;
import static soporte.Dialogos.esperar;

import java.awt.Color;
import java.time.LocalDateTime;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import paciente.Rol;
import paciente.Usuario;
import soporte.Dialogos;

/**
 * CU15 - Cliente: uso de la pantalla de creación de informes con el servicio simulado.
 * Los diálogos se responden automáticamente con la clase de apoyo Dialogos.
 */
class PantallaCrearInformeTest {

    private static final Usuario MEDICO = new Usuario("drlopez", Rol.MEDICO);
    private static final LocalDateTime FECHA = LocalDateTime.of(2026, 11, 20, 9, 0);

    private Dialogos dialogos;
    private InformesServiceSimulado servicio;
    private PantallaCrearInforme pantalla;

    @BeforeEach
    void setUp() {
        dialogos = Dialogos.instalar();
        servicio = new InformesServiceSimulado()
                .conSolicitud(new SolicitudPendienteInforme(1, 10, 5, FECHA), true)
                .conSolicitud(new SolicitudPendienteInforme(2, 20, 6, FECHA.minusDays(2)), true)
                .conSolicitud(new SolicitudPendienteInforme(3, 30, 7, FECHA.minusDays(1)), false);
    }

    @AfterEach
    void tearDown() {
        dialogos.close();
    }

    // ---- Utilidades ----

    private void abrir(InformesService servicioPantalla) {
        enEdt(() -> {
            pantalla = new PantallaCrearInforme(servicioPantalla, MEDICO);
            pantalla.setVisible(true);
        });
        esperar(() -> boton("actualizar").isEnabled() && !estado().endsWith("..."));
    }

    private void abrir() {
        abrir(servicio);
    }

    private JTable tabla() { return campo(pantalla, "tabla", JTable.class); }
    private int filas() { return consultar(() -> tabla().getRowCount()); }
    private String estado() { return campo(pantalla, "estado", JLabel.class).getText(); }
    private JButton boton(String nombre) { return campo(pantalla, nombre, JButton.class); }
    private JTextArea area(String nombre) { return campo(pantalla, nombre, JTextArea.class); }
    private JLabel etiqueta(String nombre) { return campo(pantalla, nombre, JLabel.class); }

    private void seleccionarFila(int fila) {
        enEdt(() -> tabla().setRowSelectionInterval(fila, fila));
    }

    private void escribir(String hallazgos, String conclusion, String recomendaciones) {
        enEdt(() -> {
            area("hallazgos").setText(hallazgos);
            area("conclusion").setText(conclusion);
            area("recomendaciones").setText(recomendaciones);
        });
    }

    //Pulsa el botón sin esperar: si abre un diálogo modal, Dialogos lo responde
    private void pulsar(String nombre) {
        SwingUtilities.invokeLater(() -> boton(nombre).doClick());
    }

    private int pendientesEnServicio() {
        return servicio.consultarPendientes(MEDICO).size();
    }

    // ---- Carga inicial ----

    @Test
    @DisplayName("Al abrir se muestran las pruebas realizadas pendientes de informe")
    void cargaInicial() {
        // Ejecutar
        abrir();
        // Comprobar
        assertAll(
                () -> assertEquals(2, filas()),
                () -> assertEquals(2L, consultar(() -> tabla().getValueAt(0, 0))),
                () -> assertEquals("2 prueba(s) pendiente(s) de informe", estado()),
                () -> assertEquals("Selecciona una prueba de la tabla", etiqueta("pruebaSeleccionada").getText()));
    }

    @Test
    @DisplayName("Sin prueba seleccionada el formulario y el botón de guardar están desactivados")
    void sinSeleccion() {
        // Ejecutar
        abrir();
        // Comprobar
        assertAll(
                () -> assertFalse(boton("guardar").isEnabled()),
                () -> assertFalse(area("hallazgos").isEnabled()),
                () -> assertFalse(area("conclusion").isEnabled()),
                () -> assertFalse(area("recomendaciones").isEnabled()));
    }

    @Test
    @DisplayName("Si no hay pruebas pendientes se indica claramente")
    void sinPendientes() {
        // Ejecutar
        abrir(new InformesServiceSimulado());
        // Comprobar
        assertAll(
                () -> assertEquals(0, filas()),
                () -> assertEquals("No hay pruebas realizadas pendientes de informe", estado()));
    }

    @Test
    @DisplayName("Si falla la carga se muestra el error del servicio")
    void errorAlCargar() {
        // Preparar
        InformesService sinPermiso = new InformesService() {
            @Override
            public List<SolicitudPendienteInforme> consultarPendientes(Usuario solicitante) {
                throw new SecurityException("No tienes permiso para crear informes.");
            }

            @Override
            public InformePrueba crear(Usuario solicitante, DatosCreacionInforme datos) {
                throw new UnsupportedOperationException();
            }

            @Override
            public List<ResumenInforme> listarPorPaciente(Usuario solicitante, long pacienteId) {
                throw new UnsupportedOperationException();
            }

            @Override
            public InformePrueba consultar(Usuario solicitante, long informeId) {
                throw new UnsupportedOperationException();
            }
        };
        // Ejecutar
        abrir(sinPermiso);
        esperar(() -> dialogos.algunoContiene("No tienes permiso para crear informes."));
        // Comprobar
        assertAll(
                () -> assertEquals("No se han podido cargar las pruebas pendientes de informe", estado()),
                () -> assertEquals(0, filas()));
    }

    // ---- Selección ----

    @Test
    @DisplayName("Al seleccionar una prueba se activa el formulario y se muestra cuál es")
    void seleccionarPrueba() {
        // Preparar
        abrir();
        // Ejecutar
        seleccionarFila(1);
        // Comprobar
        assertAll(
                () -> assertTrue(boton("guardar").isEnabled()),
                () -> assertTrue(area("hallazgos").isEnabled()),
                () -> assertEquals("Informe de la solicitud 1 · paciente 10 · tipo de prueba ID 5",
                        etiqueta("pruebaSeleccionada").getText()));
    }

    // ---- Guardar ----

    @Test
    @DisplayName("Guardar un informe correcto confirma, vacía el formulario y quita la prueba de la tabla")
    void guardarInforme() {
        // Preparar
        abrir();
        seleccionarFila(0);
        escribir("Nódulo de 4 mm", "Control en 6 meses", "");
        // Ejecutar
        pulsar("guardar");
        esperar(() -> tabla().getRowCount() == 1 && !estado().endsWith("..."));
        // Comprobar
        assertAll(
                () -> assertTrue(dialogos.algunoContiene("Informe 1 de la solicitud 2 guardado correctamente.")),
                () -> assertEquals(1L, consultar(() -> tabla().getValueAt(0, 0))),
                () -> assertEquals("", area("hallazgos").getText()),
                () -> assertEquals("", area("conclusion").getText()),
                () -> assertEquals("1 prueba(s) pendiente(s) de informe", estado()),
                () -> assertFalse(boton("guardar").isEnabled()),
                () -> assertEquals(1, pendientesEnServicio()));
    }

    @Test
    @DisplayName("Sin hallazgos ni conclusión se muestra el error y no se envía")
    void guardarSinTextos() {
        // Preparar
        abrir();
        seleccionarFila(0);
        escribir("  ", "", "");
        // Ejecutar
        pulsar("guardar");
        esperar(() -> dialogos.algunoContiene("Los hallazgos son obligatorios"));
        // Comprobar
        assertAll(
                () -> assertTrue(dialogos.ultimoTexto().contains("La conclusión es obligatoria")),
                () -> assertEquals(2, filas()),
                () -> assertEquals(2, pendientesEnServicio()));
    }

    @Test
    @DisplayName("Un texto de más de 2000 caracteres se marca en rojo y no se envía")
    void textoDemasiadoLargo() {
        // Preparar
        abrir();
        seleccionarFila(0);
        // Ejecutar
        escribir("h".repeat(2001), "Conclusión", "");
        pulsar("guardar");
        esperar(() -> dialogos.algunoContiene("Los hallazgos no pueden superar 2000 caracteres"));
        // Comprobar
        JLabel contador = campo(pantalla, "contadorHallazgos", JLabel.class);
        assertAll(
                () -> assertEquals("2001 / 2000", contador.getText()),
                () -> assertEquals(Color.RED, contador.getForeground()),
                () -> assertEquals(2, pendientesEnServicio()));
    }

    @Test
    @DisplayName("El contador muestra los caracteres escritos sobre el máximo")
    void contadorDeCaracteres() {
        // Preparar
        abrir();
        seleccionarFila(0);
        // Ejecutar
        escribir("Nódulo", "  Normal  ", "");
        // Comprobar
        assertAll(
                () -> assertEquals("6 / 2000", campo(pantalla, "contadorHallazgos", JLabel.class).getText()),
                () -> assertEquals("6 / 2000", campo(pantalla, "contadorConclusion", JLabel.class).getText()),
                () -> assertEquals("0 / 2000", campo(pantalla, "contadorRecomendaciones", JLabel.class).getText()));
    }

    @Test
    @DisplayName("Si el servicio rechaza el informe se muestra su error y la prueba sigue en la tabla")
    void errorDelServicioAlGuardar() {
        // Preparar: el informe de la solicitud 2 ya se creó desde otro puesto
        abrir();
        servicio.crear(MEDICO, new DatosCreacionInforme(2, "H", "C", null));
        seleccionarFila(0);
        escribir("Nódulo", "Control", "");
        // Ejecutar
        pulsar("guardar");
        esperar(() -> dialogos.algunoContiene("La prueba no está realizada o ya tiene un informe."));
        esperar(() -> !estado().endsWith("..."));
        // Comprobar
        assertAll(
                () -> assertEquals("No se ha guardado el informe", estado()),
                () -> assertEquals(2, filas()),
                () -> assertEquals("Nódulo", area("hallazgos").getText()));
    }

    @Test
    @DisplayName("Actualizar vuelve a cargar las pruebas pendientes")
    void actualizar() {
        // Preparar
        abrir();
        servicio.conSolicitud(new SolicitudPendienteInforme(4, 40, 8, FECHA), true);
        // Ejecutar
        pulsar("actualizar");
        esperar(() -> tabla().getRowCount() == 3);
        // Comprobar
        assertEquals("3 prueba(s) pendiente(s) de informe", estado());
    }

    // ---- Permisos ----

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = "MEDICO", mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("Un usuario que no es médico no puede abrir la pantalla")
    void sinPermiso(Rol rol) {
        // Preparar
        Usuario otro = new Usuario("otro", rol);
        // Ejecutar y comprobar
        assertAll(
                () -> assertFalse(PantallaCrearInforme.disponiblePara(otro)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> consultar(() -> new PantallaCrearInforme(servicio, otro))));
    }

    @Test
    @DisplayName("La pantalla está disponible para el médico y exige un servicio y un usuario")
    void disponibilidad() {
        assertAll(
                () -> assertTrue(PantallaCrearInforme.disponiblePara(MEDICO)),
                () -> assertFalse(PantallaCrearInforme.disponiblePara(null)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> consultar(() -> new PantallaCrearInforme(null, MEDICO))));
    }
}
