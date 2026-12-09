package auditoria;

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

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import paciente.Rol;
import paciente.Usuario;
import soporte.Dialogos;

/**
 * CU40 - Cliente: uso de la pantalla de auditoría de actividades con el servicio simulado.
 * Los diálogos se responden automáticamente con la clase de apoyo Dialogos.
 */
class PantallaAuditoriaActividadesTest {

    private static final Usuario ADMINISTRADOR = new Usuario("admin", Rol.ADMINISTRADOR);
    private static final LocalDateTime DIA_9 = LocalDateTime.of(2026, 12, 9, 10, 0);

    private Dialogos dialogos;
    private AuditoriaActividadesServiceSimulado servicio;
    private PantallaAuditoriaActividades pantalla;

    @BeforeEach
    void setUp() {
        dialogos = Dialogos.instalar();
        servicio = new AuditoriaActividadesServiceSimulado()
                .conActividad(actividad(1, "lucia", "/pacientes", DIA_9.minusDays(1)))
                .conActividad(actividad(2, "lucia", "/citas", DIA_9))
                .conActividad(actividad(3, "dr.lopez", "/informes", DIA_9.plusDays(1)));
    }

    @AfterEach
    void tearDown() {
        dialogos.close();
    }

    private static ActividadUsuario actividad(long id, String usuario, String recurso, LocalDateTime fecha) {
        return new ActividadUsuario(id, usuario, "ROL", fecha, OperacionActividad.MODIFICACION, recurso, id,
                ResultadoActividad.CORRECTA);
    }

    // ---- Utilidades ----

    private void abrir(AuditoriaActividadesService servicioPantalla) {
        enEdt(() -> {
            pantalla = new PantallaAuditoriaActividades(servicioPantalla, ADMINISTRADOR);
            pantalla.setVisible(true);
        });
        esperar(() -> boton("buscar").isEnabled() && !estado().endsWith("..."));
    }

    private void abrir() {
        abrir(servicio);
    }

    private JTable tabla() { return campo(pantalla, "tabla", JTable.class); }
    private int filas() { return consultar(() -> tabla().getRowCount()); }
    private String estado() { return campo(pantalla, "estado", JLabel.class).getText(); }
    private JButton boton(String nombre) { return campo(pantalla, nombre, JButton.class); }
    private JTextField campoTexto(String nombre) { return campo(pantalla, nombre, JTextField.class); }

    //Escribe los filtros y pulsa Buscar sin esperar: si se abre un diálogo, Dialogos lo responde
    private void buscar(String usuario, String recurso, String desde, String hasta) {
        SwingUtilities.invokeLater(() -> {
            campoTexto("filtroUsuario").setText(usuario);
            campoTexto("filtroRecurso").setText(recurso);
            campoTexto("filtroDesde").setText(desde);
            campoTexto("filtroHasta").setText(hasta);
            boton("buscar").doClick();
        });
    }

    // ---- Al abrir ----

    @Test
    @DisplayName("Al abrir se muestran todas las actividades, de la más reciente a la más antigua")
    void alAbrir() {
        // Ejecutar
        abrir();
        // Comprobar
        assertAll(
                () -> assertEquals(3, filas()),
                () -> assertEquals("dr.lopez", consultar(() -> tabla().getValueAt(0, 1))),
                () -> assertEquals("lucia", consultar(() -> tabla().getValueAt(2, 1))),
                () -> assertEquals("3 actividad(es)", estado()));
    }

    // ---- Filtros ----

    @Test
    @DisplayName("Filtrar por usuario muestra solo sus actividades")
    void filtrarPorUsuario() {
        // Preparar
        abrir();
        // Ejecutar
        buscar("lucia", "", "", "");
        esperar(() -> tabla().getRowCount() == 2);
        // Comprobar
        assertEquals("2 actividad(es)", estado());
    }

    @Test
    @DisplayName("Filtrar por recurso e intervalo de fechas combina los filtros")
    void filtrarPorRecursoYFechas() {
        // Preparar
        abrir();
        // Ejecutar
        buscar("", "/citas", "09/12/2026", "09/12/2026");
        esperar(() -> tabla().getRowCount() == 1);
        // Comprobar
        assertAll(
                () -> assertEquals("/citas", consultar(() -> tabla().getValueAt(0, 4))),
                () -> assertEquals("1 actividad(es)", estado()));
    }

    @Test
    @DisplayName("Si no hay actividades con esos filtros se indica claramente")
    void sinResultados() {
        // Preparar
        abrir();
        // Ejecutar
        buscar("nadie", "", "", "");
        esperar(() -> estado().equals("No hay actividades con esos filtros"));
        // Comprobar
        assertEquals(0, filas());
    }

    @ParameterizedTest(name = "desde=\"{0}\" hasta=\"{1}\"")
    @CsvSource({
        "40/12/2026, '',         La fecha desde debe tener el formato dd/MM/aaaa",
        "'',         ayer,       La fecha hasta debe tener el formato dd/MM/aaaa",
        "10/12/2026, 09/12/2026, La fecha desde no puede ser posterior a la fecha hasta"
    })
    @DisplayName("Con fechas no válidas se muestra el error y no se busca")
    void fechasNoValidas(String desde, String hasta, String mensaje) {
        // Preparar
        abrir();
        // Ejecutar
        buscar("", "", desde, hasta);
        esperar(() -> dialogos.algunoContiene(mensaje));
        // Comprobar
        assertAll(
                () -> assertTrue(dialogos.ultimoTexto().startsWith("Error en la auditoría de actividades")),
                () -> assertEquals(3, filas()),
                () -> assertEquals("3 actividad(es)", estado()));
    }

    @Test
    @DisplayName("Limpiar los filtros vacía los campos y vuelve a mostrar todas las actividades")
    void limpiarFiltros() {
        // Preparar
        abrir();
        buscar("lucia", "/citas", "", "");
        esperar(() -> tabla().getRowCount() == 1);
        // Ejecutar
        SwingUtilities.invokeLater(() -> boton("limpiar").doClick());
        esperar(() -> tabla().getRowCount() == 3);
        // Comprobar
        assertAll(
                () -> assertEquals("", campoTexto("filtroUsuario").getText()),
                () -> assertEquals("", campoTexto("filtroRecurso").getText()),
                () -> assertEquals("", campoTexto("filtroDesde").getText()),
                () -> assertEquals("", campoTexto("filtroHasta").getText()));
    }

    // ---- Errores del servicio ----

    @Test
    @DisplayName("Si el servicio devuelve un error se muestra y la tabla queda vacía")
    void errorDelServicio() {
        // Preparar: un servicio que niega la consulta
        AuditoriaActividadesService sinPermiso = (solicitante, filtro) -> {
            throw new SecurityException("No tienes permiso para consultar la auditoría de actividades.");
        };
        // Ejecutar
        enEdt(() -> {
            pantalla = new PantallaAuditoriaActividades(sinPermiso, ADMINISTRADOR);
            pantalla.setVisible(true);
        });
        esperar(() -> dialogos.algunoContiene("No tienes permiso para consultar la auditoría de actividades."));
        esperar(() -> estado().equals("No se han podido consultar las actividades"));
        // Comprobar
        assertAll(
                () -> assertEquals(0, filas()),
                () -> assertTrue(boton("buscar").isEnabled()));
    }

    @Test
    @DisplayName("El servicio recibe el filtro con los valores de la pantalla")
    void filtroEnviado() {
        // Preparar: un servicio que guarda el filtro recibido
        FiltroActividades[] recibido = new FiltroActividades[1];
        AuditoriaActividadesService espia = (solicitante, filtro) -> {
            recibido[0] = filtro;
            return List.of();
        };
        abrir(espia);
        // Ejecutar
        buscar(" lucia ", "/citas", "01/12/2026", "");
        esperar(() -> recibido[0] != null && "lucia".equals(recibido[0].usuario()));
        // Comprobar
        assertAll(
                () -> assertEquals("/citas", recibido[0].recurso()),
                () -> assertEquals(java.time.LocalDate.of(2026, 12, 1), recibido[0].desde()),
                () -> assertEquals(null, recibido[0].hasta()));
    }

    // ---- Permisos ----

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = "ADMINISTRADOR", mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("Un usuario que no es administrador no puede abrir la pantalla")
    void sinPermiso(Rol rol) {
        // Preparar
        Usuario otro = new Usuario("otro", rol);
        // Ejecutar y comprobar
        assertAll(
                () -> assertFalse(PantallaAuditoriaActividades.disponiblePara(otro)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> consultar(() -> new PantallaAuditoriaActividades(servicio, otro))));
    }

    @Test
    @DisplayName("La pantalla está disponible para el administrador y exige un servicio y un usuario")
    void disponibilidad() {
        assertAll(
                () -> assertTrue(PantallaAuditoriaActividades.disponiblePara(ADMINISTRADOR)),
                () -> assertFalse(PantallaAuditoriaActividades.disponiblePara(null)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> consultar(() -> new PantallaAuditoriaActividades(null, ADMINISTRADOR))));
    }
}
