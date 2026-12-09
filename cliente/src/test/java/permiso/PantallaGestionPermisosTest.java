package permiso;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static soporte.Dialogos.campo;
import static soporte.Dialogos.consultar;
import static soporte.Dialogos.enEdt;
import static soporte.Dialogos.esperar;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.JButton;
import javax.swing.JCheckBox;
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
import paciente.SinPermisoException;
import paciente.Usuario;
import rol.DatosRol;
import rol.RolSistema;
import rol.RolesServiceSimulado;
import soporte.Dialogos;

/**
 * CU39 - Cliente: uso de la pantalla de gestión de permisos con los servicios simulados.
 * Los diálogos se responden automáticamente con la clase de apoyo Dialogos.
 */
class PantallaGestionPermisosTest {

    private static final Usuario ADMINISTRADOR = new Usuario("admin", Rol.ADMINISTRADOR);

    private Dialogos dialogos;
    private RolesServiceSimulado roles;
    private PermisosServiceSimulado permisos;
    private RolSistema tecnico;
    private RolSistema becario;
    private PantallaGestionPermisos pantalla;

    @BeforeEach
    void setUp() throws SinPermisoException {
        dialogos = Dialogos.instalar();
        roles = new RolesServiceSimulado();
        tecnico = roles.crear(ADMINISTRADOR, new DatosRol("Técnico", "Realiza pruebas"));
        becario = roles.crear(ADMINISTRADOR, new DatosRol("Becario", "Rol antiguo"));
        roles.desactivar(ADMINISTRADOR, becario.id());
        permisos = new PermisosServiceSimulado(roles).conPermisos(tecnico.id(), List.of("PRUEBAS_REALIZAR"));
    }

    @AfterEach
    void tearDown() {
        dialogos.close();
    }

    // ---- Utilidades ----

    private void abrir(PermisosService servicio) {
        enEdt(() -> {
            pantalla = new PantallaGestionPermisos(servicio, roles, ADMINISTRADOR);
            pantalla.setVisible(true);
        });
        esperar(() -> tabla().getRowCount() > 0 && !estado().endsWith("..."));
    }

    private void abrir() {
        abrir(permisos);
    }

    private JTable tabla() { return campo(pantalla, "tabla", JTable.class); }
    private String estado() { return campo(pantalla, "estado", JLabel.class).getText(); }
    private String aviso() { return campo(pantalla, "aviso", JLabel.class).getText(); }
    private JButton boton(String nombre) { return campo(pantalla, nombre, JButton.class); }

    @SuppressWarnings("unchecked")
    private JCheckBox casilla(String codigo) {
        Map<String, JCheckBox> casillas = campo(pantalla, "casillas", Map.class);
        return casillas.get(codigo);
    }

    //Selecciona el rol por su nombre y espera a que se carguen sus permisos
    private void seleccionar(String nombre) {
        enEdt(() -> {
            for (int i = 0; i < tabla().getRowCount(); i++) {
                if (nombre.equals(tabla().getValueAt(i, 0))) tabla().setRowSelectionInterval(i, i);
            }
        });
        esperar(() -> estado().contains("del rol " + nombre));
    }

    // ---- Al abrir ----

    @Test
    @DisplayName("Al abrir se muestran los roles de CU38 y una casilla por cada permiso del catálogo")
    void alAbrir() {
        // Ejecutar
        abrir();
        // Comprobar
        assertAll(
                () -> assertEquals(6, consultar(() -> tabla().getRowCount())),
                () -> assertEquals("6 rol(es)", estado()),
                () -> assertEquals(11, consultar(() -> campo(pantalla, "casillas", Map.class).size())),
                () -> assertEquals("Selecciona un rol para ver sus permisos", aviso()),
                () -> assertFalse(boton("guardar").isEnabled()),
                () -> assertFalse(boton("historial").isEnabled()));
    }

    // ---- Roles protegidos ----

    @Test
    @DisplayName("Un rol básico muestra sus permisos fijos en modo de solo lectura")
    void rolBasico() {
        // Preparar
        abrir();
        // Ejecutar
        seleccionar("MEDICO");
        // Comprobar
        assertAll(
                () -> assertEquals("Rol básico: sus permisos son fijos y no se pueden modificar", aviso()),
                () -> assertTrue(casilla("INFORMES_CREAR").isSelected()),
                () -> assertFalse(casilla("PACIENTES_GESTIONAR").isSelected()),
                () -> assertFalse(casilla("INFORMES_CREAR").isEnabled()),
                () -> assertFalse(boton("guardar").isEnabled()),
                () -> assertTrue(boton("historial").isEnabled()));
    }

    @Test
    @DisplayName("Un rol inactivo se muestra en modo de solo lectura")
    void rolInactivo() {
        // Preparar
        abrir();
        // Ejecutar
        seleccionar("Becario");
        // Comprobar
        assertAll(
                () -> assertEquals("Rol inactivo: sus permisos no se pueden modificar", aviso()),
                () -> assertFalse(casilla("PRUEBAS_REALIZAR").isEnabled()),
                () -> assertFalse(boton("guardar").isEnabled()));
    }

    // ---- Rol personalizado ----

    @Test
    @DisplayName("En un rol personalizado activo las casillas se pueden cambiar y Guardar se activa solo con cambios")
    void guardarSoloConCambios() {
        // Preparar
        abrir();
        seleccionar("Técnico");
        boolean antes = consultar(() -> boton("guardar").isEnabled());
        // Ejecutar: marcar y volver a desmarcar
        enEdt(() -> casilla("AUDITORIA_CONSULTAR").doClick());
        boolean conCambio = consultar(() -> boton("guardar").isEnabled());
        enEdt(() -> casilla("AUDITORIA_CONSULTAR").doClick());
        // Comprobar
        assertAll(
                () -> assertTrue(casilla("PRUEBAS_REALIZAR").isSelected()),
                () -> assertTrue(casilla("PRUEBAS_REALIZAR").isEnabled()),
                () -> assertFalse(antes),
                () -> assertTrue(conCambio),
                () -> assertFalse(boton("guardar").isEnabled()));
    }

    @Test
    @DisplayName("Guardar los permisos confirma el cambio y el servicio los guarda")
    void guardarPermisos() {
        // Preparar
        abrir();
        seleccionar("Técnico");
        enEdt(() -> casilla("INFORMES_CONSULTAR").doClick());
        // Ejecutar
        SwingUtilities.invokeLater(() -> boton("guardar").doClick());
        esperar(() -> dialogos.algunoContiene("Permisos del rol Técnico guardados: 2 permiso(s)."));
        esperar(() -> estado().equals("2 permiso(s) del rol Técnico"));
        // Comprobar
        assertAll(
                () -> assertEquals(List.of("PRUEBAS_REALIZAR", "INFORMES_CONSULTAR"),
                        permisos.consultarPermisosDeRol(ADMINISTRADOR, tecnico.id())),
                () -> assertFalse(boton("guardar").isEnabled()),
                () -> assertEquals(1, permisos.consultarHistorial(ADMINISTRADOR, tecnico.id()).size()));
    }

    @Test
    @DisplayName("Si el servicio rechaza el cambio se muestra su error y no se guarda nada")
    void errorAlGuardar() {
        // Preparar: el rol se desactiva desde otro puesto después de abrir la pantalla
        abrir();
        seleccionar("Técnico");
        enEdt(() -> casilla("INFORMES_CONSULTAR").doClick());
        enEdt(() -> {
            try {
                roles.desactivar(ADMINISTRADOR, tecnico.id());
            } catch (SinPermisoException e) {
                throw new IllegalStateException(e);
            }
        });
        // Ejecutar
        SwingUtilities.invokeLater(() -> boton("guardar").doClick());
        esperar(() -> dialogos.algunoContiene("Los permisos de un rol básico o inactivo no se pueden modificar."));
        esperar(() -> estado().equals("No se han guardado los permisos"));
        // Comprobar
        assertEquals(List.of("PRUEBAS_REALIZAR"), permisos.consultarPermisosDeRol(ADMINISTRADOR, tecnico.id()));
    }

    // ---- Historial ----

    @Test
    @DisplayName("Ver historial muestra los cambios del rol con los nombres de los permisos")
    void verHistorial() {
        // Preparar
        permisos.asignarPermisos(ADMINISTRADOR, tecnico.id(), new DatosPermisos(List.of("INFORMES_CONSULTAR")));
        AtomicReference<String> texto = new AtomicReference<>();
        dialogos.responder(d -> {
            texto.set(Dialogos.primero(d, JTextArea.class).getText());
            Dialogos.aceptar(d);
        });
        abrir();
        seleccionar("Técnico");
        // Ejecutar
        SwingUtilities.invokeLater(() -> boton("historial").doClick());
        esperar(() -> estado().equals("1 cambio(s) de permisos"));
        // Comprobar
        assertAll(
                () -> assertTrue(texto.get().startsWith("Cambios de permisos del rol Técnico:")),
                () -> assertTrue(texto.get().contains("Antes: Realizar pruebas e imágenes")),
                () -> assertTrue(texto.get().contains("Después: Consultar informes de pacientes")));
    }

    // ---- Errores y actualizar ----

    @Test
    @DisplayName("Si no se puede cargar el catálogo se muestra el error del servicio")
    void errorAlCargarCatalogo() {
        // Preparar: un servicio que niega el catálogo
        PermisosService sinCatalogo = new PermisosServiceSimulado(roles) {
            @Override
            public List<Permiso> consultarCatalogo(Usuario solicitante) {
                throw new SecurityException("No tienes permiso para gestionar permisos.");
            }
        };
        // Ejecutar
        enEdt(() -> {
            pantalla = new PantallaGestionPermisos(sinCatalogo, roles, ADMINISTRADOR);
            pantalla.setVisible(true);
        });
        esperar(() -> dialogos.algunoContiene("No tienes permiso para gestionar permisos."));
        // Comprobar
        esperar(() -> estado().equals("No se ha podido cargar el catálogo de permisos"));
        assertEquals(0, consultar(() -> tabla().getRowCount()));
    }

    @Test
    @DisplayName("Actualizar vuelve a cargar los roles de CU38")
    void actualizar() throws SinPermisoException {
        // Preparar
        abrir();
        roles.crear(ADMINISTRADOR, new DatosRol("Enfermería", "Nuevo rol"));
        // Ejecutar
        SwingUtilities.invokeLater(() -> boton("actualizar").doClick());
        esperar(() -> tabla().getRowCount() == 7);
        // Comprobar
        assertEquals("7 rol(es)", estado());
    }

    // ---- Permisos de la pantalla ----

    @ParameterizedTest
    @EnumSource(value = Rol.class, names = "ADMINISTRADOR", mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("Un usuario que no es administrador no puede abrir la pantalla")
    void sinPermiso(Rol rol) {
        // Preparar
        Usuario otro = new Usuario("otro", rol);
        // Ejecutar y comprobar
        assertAll(
                () -> assertFalse(PantallaGestionPermisos.disponiblePara(otro)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> consultar(() -> new PantallaGestionPermisos(permisos, roles, otro))));
    }

    @Test
    @DisplayName("La pantalla está disponible para el administrador y exige sus dos servicios")
    void disponibilidad() {
        assertAll(
                () -> assertTrue(PantallaGestionPermisos.disponiblePara(ADMINISTRADOR)),
                () -> assertFalse(PantallaGestionPermisos.disponiblePara(null)),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> consultar(() -> new PantallaGestionPermisos(null, roles, ADMINISTRADOR))),
                () -> assertThrows(IllegalArgumentException.class,
                        () -> consultar(() -> new PantallaGestionPermisos(permisos, null, ADMINISTRADOR))));
    }
}
