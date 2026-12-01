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

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import paciente.Rol;
import paciente.Usuario;
import soporte.Dialogos;

/**
 * CU16 - Cliente: uso de la pantalla de consulta de informes con el servicio simulado.
 * Los diálogos se responden automáticamente con la clase de apoyo Dialogos.
 */
class PantallaConsultarInformesTest {

    private static final Usuario MEDICO = new Usuario("drlopez", Rol.MEDICO);
    private static final LocalDateTime FECHA = LocalDateTime.of(2026, 11, 30, 10, 0);

    private Dialogos dialogos;
    private InformesServiceSimulado servicio;
    private PantallaConsultarInformes pantalla;

    @BeforeEach
    void setUp() {
        dialogos = Dialogos.instalar();
        servicio = new InformesServiceSimulado()
                .conInforme(new InformePrueba(1, 5, 101, 1, "Sin alteraciones", "Normal", null,
                        "dra.garcia", FECHA.minusDays(10)))
                .conInforme(new InformePrueba(2, 6, 101, 2, "Nódulo de 4 mm", "Baja sospecha",
                        "Control en 6 meses", "dr.lopez", FECHA))
                .conPaciente(105);
    }

    @AfterEach
    void tearDown() {
        dialogos.close();
    }

    // ---- Utilidades ----

    private void abrir(InformesService servicioPantalla) {
        enEdt(() -> {
            pantalla = new PantallaConsultarInformes(servicioPantalla, MEDICO);
            pantalla.setVisible(true);
        });
    }

    private void abrir() {
        abrir(servicio);
    }

    private JTable tabla() { return campo(pantalla, "tabla", JTable.class); }
    private int filas() { return consultar(() -> tabla().getRowCount()); }
    private String estado() { return campo(pantalla, "estado", JLabel.class).getText(); }
    private JButton boton(String nombre) { return campo(pantalla, nombre, JButton.class); }

    //Escribe el id y pulsa Buscar sin esperar: si se abre un diálogo modal, Dialogos lo responde
    private void buscar(String texto) {
        SwingUtilities.invokeLater(() -> {
            campo(pantalla, "pacienteId", JTextField.class).setText(texto);
            boton("buscar").doClick();
        });
    }

    //Espera a que termine la búsqueda (el estado deja de terminar en "...")
    private void buscarYEsperar(String texto) {
        buscar(texto);
        esperar(() -> !estado().endsWith("...") && !estado().startsWith("Escribe") && boton("buscar").isEnabled());
    }

    // ---- Al abrir ----

    @Test
    @DisplayName("Al abrir la pantalla no hay informes y se pide el id del paciente")
    void alAbrir() {
        // Ejecutar
        abrir();
        // Comprobar
        assertAll(
                () -> assertEquals(0, filas()),
                () -> assertFalse(boton("verInforme").isEnabled()),
                () -> assertEquals("Escribe el id del paciente y pulsa Buscar", estado()));
    }

    // ---- Buscar ----

    @Test
    @DisplayName("Buscar un paciente muestra sus informes del más reciente al más antiguo")
    void buscarPaciente() {
        // Preparar
        abrir();
        // Ejecutar
        buscarYEsperar("101");
        // Comprobar
        assertAll(
                () -> assertEquals(2, filas()),
                () -> assertEquals(2L, consultar(() -> tabla().getValueAt(0, 0))),
                () -> assertEquals("dr.lopez", consultar(() -> tabla().getValueAt(0, 3))),
                () -> assertEquals("2 informe(s) del paciente 101", estado()),
                () -> assertFalse(boton("verInforme").isEnabled()));
    }

    @Test
    @DisplayName("Si el paciente no tiene informes se indica claramente")
    void pacienteSinInformes() {
        // Preparar
        abrir();
        // Ejecutar
        buscarYEsperar("105");
        // Comprobar
        assertAll(
                () -> assertEquals(0, filas()),
                () -> assertEquals("El paciente 105 no tiene informes", estado()));
    }

    @ParameterizedTest(name = "id \"{0}\"")
    @ValueSource(strings = {"", "abc", "0", "-1"})
    @DisplayName("Con un id no válido se muestra un error y no se busca nada")
    void idNoValido(String texto) {
        // Preparar
        abrir();
        // Ejecutar
        buscar(texto);
        esperar(() -> dialogos.algunoContiene("Error al consultar informes"));
        // Comprobar
        assertAll(
                () -> assertTrue(dialogos.ultimoTexto().contains("id del paciente")),
                () -> assertEquals(0, filas()),
                () -> assertEquals("Escribe el id del paciente y pulsa Buscar", estado()));
    }

    @Test
    @DisplayName("Si el paciente no existe se muestra el error del servicio y se vacía la tabla")
    void pacienteInexistente() {
        // Preparar
        abrir();
        buscarYEsperar("101");
        // Ejecutar
        buscar("999");
        esperar(() -> dialogos.algunoContiene("No se ha encontrado el paciente o el informe."));
        esperar(() -> estado().equals("No se han podido consultar los informes"));
        // Comprobar
        assertAll(
                () -> assertEquals(0, filas()),
                () -> assertFalse(boton("verInforme").isEnabled()));
    }

    @Test
    @DisplayName("Pulsar Intro en el campo del id también busca")
    void buscarConIntro() {
        // Preparar
        abrir();
        // Ejecutar
        SwingUtilities.invokeLater(() -> {
            JTextField campoId = campo(pantalla, "pacienteId", JTextField.class);
            campoId.setText("101");
            campoId.postActionEvent();
        });
        esperar(() -> tabla().getRowCount() == 2);
        // Comprobar
        assertEquals("2 informe(s) del paciente 101", estado());
    }

    // ---- Ver informe ----

    @Test
    @DisplayName("Al seleccionar un informe se puede abrir y se lee su contenido completo")
    void verInforme() {
        // Preparar: guarda el texto del diálogo antes de cerrarlo
        AtomicReference<JTextArea> texto = new AtomicReference<>();
        dialogos.responder(d -> {
            texto.set(Dialogos.primero(d, JTextArea.class));
            Dialogos.aceptar(d);
        });
        abrir();
        buscarYEsperar("101");
        enEdt(() -> tabla().setRowSelectionInterval(0, 0));
        // Ejecutar
        SwingUtilities.invokeLater(() -> boton("verInforme").doClick());
        esperar(() -> estado().equals("Informe 2 consultado"));
        // Comprobar
        assertAll(
                () -> assertTrue(dialogos.algunoContiene("Informe 2")),
                () -> assertFalse(texto.get().isEditable()),
                () -> assertTrue(texto.get().getText().contains("Hallazgos:\nNódulo de 4 mm")),
                () -> assertTrue(texto.get().getText().contains("Recomendaciones:\nControl en 6 meses")));
    }

    @Test
    @DisplayName("El botón Ver informe solo se activa con un informe seleccionado")
    void botonSoloConSeleccion() {
        // Preparar
        abrir();
        buscarYEsperar("101");
        // Ejecutar
        enEdt(() -> tabla().setRowSelectionInterval(1, 1));
        boolean conSeleccion = consultar(() -> boton("verInforme").isEnabled());
        enEdt(() -> tabla().clearSelection());
        // Comprobar
        assertAll(
                () -> assertTrue(conSeleccion),
                () -> assertFalse(boton("verInforme").isEnabled()));
    }

    @Test
    @DisplayName("Si falla la consulta del informe se muestra el error del servicio")
    void errorAlVerInforme() {
        // Preparar: un servicio que lista un informe pero no deja consultarlo
        InformesService sinDetalle = new InformesService() {
            @Override
            public List<SolicitudPendienteInforme> consultarPendientes(Usuario solicitante) {
                return List.of();
            }

            @Override
            public InformePrueba crear(Usuario solicitante, DatosCreacionInforme datos) {
                throw new UnsupportedOperationException();
            }

            @Override
            public List<ResumenInforme> listarPorPaciente(Usuario solicitante, long pacienteId) {
                return List.of(new ResumenInforme(7, 1, 1, "dr.lopez", FECHA));
            }

            @Override
            public InformePrueba consultar(Usuario solicitante, long informeId) {
                throw new SecurityException("No tienes permiso para consultar informes.");
            }
        };
        abrir(sinDetalle);
        buscarYEsperar("101");
        enEdt(() -> tabla().setRowSelectionInterval(0, 0));
        // Ejecutar
        SwingUtilities.invokeLater(() -> boton("verInforme").doClick());
        esperar(() -> dialogos.algunoContiene("No tienes permiso para consultar informes."));
        // Comprobar
        esperar(() -> estado().equals("No se ha podido abrir el informe"));
        assertEquals(1, filas());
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
                () -> assertFalse(PantallaConsultarInformes.disponiblePara(otro)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> consultar(() -> new PantallaConsultarInformes(servicio, otro))));
    }

    @Test
    @DisplayName("La pantalla está disponible para el médico y exige un servicio y un usuario")
    void disponibilidad() {
        assertAll(
                () -> assertTrue(PantallaConsultarInformes.disponiblePara(MEDICO)),
                () -> assertFalse(PantallaConsultarInformes.disponiblePara(null)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> consultar(() -> new PantallaConsultarInformes(null, MEDICO))));
    }
}
