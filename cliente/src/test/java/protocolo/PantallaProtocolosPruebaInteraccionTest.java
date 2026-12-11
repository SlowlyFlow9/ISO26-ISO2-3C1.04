package protocolo;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.FutureTask;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JList;
import javax.swing.JOptionPane;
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
import paciente.SinPermisoException;
import paciente.Usuario;

class PantallaProtocolosPruebaInteraccionTest {

    private static final Usuario ADMIN =
            new Usuario("admin", Rol.ADMINISTRADOR);

    private static final List<TipoPruebaOpcion> TIPOS = List.of(
            new TipoPruebaOpcion(1L, "Radiografía", true),
            new TipoPruebaOpcion(2L, "TAC", true),
            new TipoPruebaOpcion(3L, "Resonancia", false));

    private ServicioPruebas servicio;

    private PantallaProtocolosPrueba pantalla;

    private final List<String> mensajes = new ArrayList<>();
    private final List<String> errores = new ArrayList<>();

    private int confirmacion;
    private int confirmacionesSolicitadas;

    private static class ServicioPruebas
            extends ProtocolosPruebaServiceSimulado {

        private boolean fallarCreacion;
        private boolean fallarModificacion;
        private boolean fallarDesactivacion;

        ServicioPruebas() {

            super(List.of(1L, 2L, 3L, 99L));
        }

        @Override
        public ProtocoloPrueba crear(
                Usuario usuario,
                ProtocoloPrueba datos)
                throws SinPermisoException,
                DatosProtocoloInvalidosException,
                TipoPruebaNoEncontradoException {

            if (fallarCreacion) {

                throw new DatosProtocoloInvalidosException(
                        List.of("Datos rechazados por el servicio"));
            }

            return super.crear(usuario, datos);
        }

        @Override
        public ProtocoloPrueba modificar(
                Usuario usuario,
                long id,
                ProtocoloPrueba datos)
                throws SinPermisoException,
                DatosProtocoloInvalidosException,
                TipoPruebaNoEncontradoException,
                ProtocoloNoEncontradoException {

            if (fallarModificacion) {

                throw new ProtocoloNoEncontradoException(
                        "El protocolo ya no existe");
            }

            return super.modificar(usuario, id, datos);
        }

        @Override
        public void desactivar(
                Usuario usuario,
                long id)
                throws SinPermisoException,
                ProtocoloNoEncontradoException {

            if (fallarDesactivacion) {

                throw new ProtocoloNoEncontradoException(
                        "No se puede desactivar el protocolo");
            }

            super.desactivar(usuario, id);
        }
    }

    @BeforeEach
    void preparar() throws Exception {

        servicio = new ServicioPruebas();

        confirmacion = JOptionPane.YES_OPTION;

        enEdt(() -> abrirPantalla(ADMIN, TIPOS));
    }

    @AfterEach
    void cerrar() throws Exception {

        enEdt(() -> {

            if (pantalla != null) {
                pantalla.dispose();
            }
        });
    }

    private void abrirPantalla(
            Usuario usuario,
            List<TipoPruebaOpcion> tipos) {

        if (pantalla != null) {
            pantalla.dispose();
        }

        pantalla = new PantallaProtocolosPrueba(
                servicio,
                usuario,
                tipos,
                mensajes::add,
                errores::add,
                () -> {

                    confirmacionesSolicitadas++;
                    return confirmacion;
                });
    }

    private ProtocoloPrueba datos(
            String nombre,
            long tipoId) {

        ProtocoloPrueba p = new ProtocoloPrueba();

        p.setNombre(nombre);
        p.setDescripcion("Descripción de la prueba");
        p.setTipoPruebaId(tipoId);

        return p;
    }

    private ProtocoloPrueba crearProtocolo(
            String nombre,
            long tipoId) throws Exception {

        return servicio.crear(
                ADMIN,
                datos(nombre, tipoId));
    }

    private void rellenarFormulario() {

        campo("nombre").setText("Protocolo de TAC");

        campo("descripcion").setText(
                "Descripción del protocolo");

        combo("tipo").setSelectedIndex(1);

        campo("instrucciones").setText(
                "Preparar al paciente");

        casilla("contraste").setSelected(true);
        casilla("consentimiento").setSelected(true);

        campo("seguridad").setText(
                "Comprobar alergias");
    }

    private JTextField campo(String nombre) {

        return componente(nombre, JTextField.class);
    }

    private JComboBox<?> combo(String nombre) {

        return componente(nombre, JComboBox.class);
    }

    private JCheckBox casilla(String nombre) {

        return componente(nombre, JCheckBox.class);
    }

    private JButton boton(String nombre) {

        return componente(nombre, JButton.class);
    }

    private JList<?> lista() {

        return componente("listaProtocolos", JList.class);
    }

    private void pulsar(String nombre) {

        boton(nombre).doClick(0);
    }

    private <T extends Component> T componente(
            String nombre,
            Class<T> tipo) {

        T resultado = buscar(
                pantalla.getContentPane(),
                nombre,
                tipo);

        assertNotNull(resultado, nombre);

        return resultado;
    }

    private static <T extends Component> T buscar(
            Container contenedor,
            String nombre,
            Class<T> tipo) {

        for (Component elemento
                : contenedor.getComponents()) {

            if (nombre.equals(elemento.getName())
                    && tipo.isInstance(elemento)) {

                return tipo.cast(elemento);
            }

            if (elemento instanceof Container hijo) {

                T encontrado = buscar(hijo, nombre, tipo);

                if (encontrado != null) {
                    return encontrado;
                }
            }
        }

        return null;
    }

    @FunctionalInterface
    private interface Accion {

        void ejecutar() throws Exception;
    }

    private static void enEdt(Accion accion)
            throws Exception {

        FutureTask<Void> tarea = new FutureTask<>(() -> {

            accion.ejecutar();

            return null;
        });

        SwingUtilities.invokeAndWait(tarea);

        tarea.get();
    }

    @Test
    @DisplayName("La pantalla comienza sin protocolos registrados")
    void listadoInicialVacio() throws Exception {

        enEdt(() -> {

            assertEquals(0, lista().getModel().getSize());

            assertEquals("", campo("nombre").getText());

            assertFalse(boton("desactivar").isEnabled());

            assertTrue(boton("guardar").isVisible());

            assertTrue(errores.isEmpty());
        });
    }

    @Test
    @DisplayName("El formulario solo permite tipos de prueba activos")
    void tiposDisponibles() throws Exception {

        enEdt(() -> {

            assertEquals(4, combo("filtroTipo").getItemCount());

            assertEquals(2, combo("tipo").getItemCount());

            assertEquals(
                    "Radiografía",
                    combo("tipo").getItemAt(0).toString());

            assertEquals(
                    "TAC",
                    combo("tipo").getItemAt(1).toString());
        });
    }

    @Test
    @DisplayName("Crear un protocolo actualiza el listado y el servicio")
    void crearProtocolo() throws Exception {

        enEdt(() -> {

            rellenarFormulario();

            pulsar("guardar");

            assertAll(
                    () -> assertEquals(
                            1, lista().getModel().getSize()),
                    () -> assertEquals(
                            "Protocolo de TAC | TAC | Activo",
                            lista().getModel().getElementAt(0)),
                    () -> assertEquals(
                            List.of("Protocolo creado correctamente"),
                            mensajes),
                    () -> assertTrue(errores.isEmpty()),
                    () -> assertEquals(
                            "", campo("nombre").getText())
            );
        });

        ProtocoloPrueba creado =
                servicio.consultar(ADMIN, 1L);

        assertAll(
                () -> assertEquals(
                        "Protocolo de TAC", creado.getNombre()),
                () -> assertEquals(
                        "Descripción del protocolo",
                        creado.getDescripcion()),
                () -> assertEquals(
                        2L, creado.getTipoPruebaId()),
                () -> assertEquals(
                        "Preparar al paciente",
                        creado.getInstruccionesRealizacion()),
                () -> assertTrue(creado.isRequiereContraste()),
                () -> assertTrue(creado.isRequiereConsentimiento()),
                () -> assertEquals(
                        "Comprobar alergias",
                        creado.getRequisitosSeguridad()),
                () -> assertTrue(creado.isActivo())
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {"nombre", "descripcion"})
    @DisplayName("Los campos obligatorios vacíos impiden guardar")
    void campoObligatorioVacio(String nombreCampo)
            throws Exception {

        enEdt(() -> {

            rellenarFormulario();

            campo(nombreCampo).setText(" ");

            pulsar("guardar");

            assertEquals(1, errores.size());

            assertTrue(errores.get(0).contains("obligatori"));

            assertTrue(mensajes.isEmpty());

            assertEquals(0, lista().getModel().getSize());
        });

        assertTrue(servicio.listar(ADMIN, null, null).isEmpty());
    }

    @Test
    @DisplayName("No se puede guardar sin seleccionar tipo de prueba")
    void tipoNoSeleccionado() throws Exception {

        enEdt(() -> {

            rellenarFormulario();

            combo("tipo").setSelectedIndex(-1);

            pulsar("guardar");

            assertEquals(1, errores.size());

            assertTrue(errores.get(0).contains(
                    "El tipo de prueba es obligatorio"));

            assertTrue(mensajes.isEmpty());
        });

        assertTrue(servicio.listar(ADMIN, null, null).isEmpty());
    }

    @Test
    @DisplayName("Seleccionar un protocolo carga todos sus datos")
    void seleccionarProtocolo() throws Exception {

        ProtocoloPrueba p = datos("Protocolo TAC", 2L);

        p.setInstruccionesRealizacion("Preparación previa");
        p.setRequiereContraste(true);
        p.setRequiereConsentimiento(true);
        p.setRequisitosSeguridad("Control de alergias");

        servicio.crear(ADMIN, p);

        enEdt(() -> {

            pulsar("filtrar");

            lista().setSelectedIndex(0);

            assertAll(
                    () -> assertEquals(
                            "Protocolo TAC",
                            campo("nombre").getText()),
                    () -> assertEquals(
                            "Descripción de la prueba",
                            campo("descripcion").getText()),
                    () -> assertEquals(
                            1, combo("tipo").getSelectedIndex()),
                    () -> assertEquals(
                            "Preparación previa",
                            campo("instrucciones").getText()),
                    () -> assertTrue(
                            casilla("contraste").isSelected()),
                    () -> assertTrue(
                            casilla("consentimiento").isSelected()),
                    () -> assertEquals(
                            "Control de alergias",
                            campo("seguridad").getText()),
                    () -> assertTrue(
                            boton("desactivar").isEnabled())
            );
        });
    }

    @Test
    @DisplayName("Los campos opcionales nulos se muestran vacíos")
    void datosOpcionalesNulos() throws Exception {

        crearProtocolo("Radiografía", 1L);

        enEdt(() -> {

            pulsar("filtrar");

            lista().setSelectedIndex(0);

            assertEquals("", campo("instrucciones").getText());

            assertEquals("", campo("seguridad").getText());

            assertFalse(casilla("contraste").isSelected());

            assertFalse(casilla("consentimiento").isSelected());
        });
    }

    @Test
    @DisplayName("Modificar conserva el identificador del protocolo")
    void modificarProtocolo() throws Exception {

        ProtocoloPrueba creado =
                crearProtocolo("Protocolo anterior", 1L);

        enEdt(() -> {

            pulsar("filtrar");

            lista().setSelectedIndex(0);

            rellenarFormulario();

            campo("nombre").setText("Protocolo modificado");

            pulsar("guardar");

            assertEquals(1, lista().getModel().getSize());

            assertEquals(
                    "Protocolo modificado | TAC | Activo",
                    lista().getModel().getElementAt(0));

            assertEquals(
                    List.of("Protocolo modificado correctamente"),
                    mensajes);

            assertTrue(errores.isEmpty());
        });

        ProtocoloPrueba modificado =
                servicio.consultar(ADMIN, creado.getId());

        assertAll(
                () -> assertEquals(
                        creado.getId(), modificado.getId()),
                () -> assertEquals(
                        "Protocolo modificado",
                        modificado.getNombre()),
                () -> assertEquals(
                        2L, modificado.getTipoPruebaId()),
                () -> assertTrue(
                        modificado.isRequiereContraste())
        );
    }

    @Test
    @DisplayName("Nuevo protocolo limpia el formulario y permite otra alta")
    void nuevoProtocolo() throws Exception {

        crearProtocolo("Protocolo anterior", 1L);

        enEdt(() -> {

            pulsar("filtrar");

            lista().setSelectedIndex(0);

            pulsar("nuevo");

            assertEquals(-1, lista().getSelectedIndex());

            assertEquals("", campo("nombre").getText());

            assertEquals("", campo("descripcion").getText());

            assertFalse(boton("desactivar").isEnabled());

            rellenarFormulario();

            pulsar("guardar");

            assertEquals(2, lista().getModel().getSize());
        });

        assertEquals(
                2, servicio.listar(ADMIN, null, null).size());

        assertEquals(
                "Protocolo anterior",
                servicio.consultar(ADMIN, 1L).getNombre());
    }

    @Test
    @DisplayName("Filtrar por tipo muestra únicamente sus protocolos")
    void filtrarPorTipo() throws Exception {

        crearProtocolo("Protocolo RX", 1L);
        crearProtocolo("Protocolo TAC", 2L);

        enEdt(() -> {

            combo("filtroTipo").setSelectedIndex(2);

            pulsar("filtrar");

            assertEquals(1, lista().getModel().getSize());

            assertEquals(
                    "Protocolo TAC | TAC | Activo",
                    lista().getModel().getElementAt(0));

            combo("filtroTipo").setSelectedIndex(0);

            pulsar("filtrar");

            assertEquals(2, lista().getModel().getSize());
        });
    }

    @Test
    @DisplayName("Filtrar por estado distingue activos e inactivos")
    void filtrarPorEstado() throws Exception {

        crearProtocolo("Protocolo activo", 1L);

        ProtocoloPrueba inactivo =
                crearProtocolo("Protocolo inactivo", 2L);

        servicio.desactivar(ADMIN, inactivo.getId());

        enEdt(() -> {

            combo("filtroEstado").setSelectedIndex(1);

            pulsar("filtrar");

            assertEquals(1, lista().getModel().getSize());

            assertEquals(
                    "Protocolo activo | Radiografía | Activo",
                    lista().getModel().getElementAt(0));

            combo("filtroEstado").setSelectedIndex(2);

            pulsar("filtrar");

            assertEquals(1, lista().getModel().getSize());

            assertEquals(
                    "Protocolo inactivo | TAC | Inactivo",
                    lista().getModel().getElementAt(0));

            combo("filtroEstado").setSelectedIndex(0);

            pulsar("filtrar");

            assertEquals(2, lista().getModel().getSize());
        });
    }

    @Test
    @DisplayName("Los filtros pueden combinar tipo y estado")
    void filtrosCombinados() throws Exception {

        crearProtocolo("RX activo", 1L);
        crearProtocolo("TAC activo", 2L);

        ProtocoloPrueba inactivo =
                crearProtocolo("TAC inactivo", 2L);

        servicio.desactivar(ADMIN, inactivo.getId());

        enEdt(() -> {

            combo("filtroTipo").setSelectedIndex(2);

            combo("filtroEstado").setSelectedIndex(2);

            pulsar("filtrar");

            assertEquals(1, lista().getModel().getSize());

            assertEquals(
                    "TAC inactivo | TAC | Inactivo",
                    lista().getModel().getElementAt(0));
        });
    }

    @Test
    @DisplayName("Un filtro sin resultados deja el listado vacío")
    void filtroSinResultados() throws Exception {

        crearProtocolo("Protocolo RX", 1L);

        enEdt(() -> {

            combo("filtroTipo").setSelectedIndex(2);

            pulsar("filtrar");

            assertEquals(0, lista().getModel().getSize());

            assertEquals("", campo("nombre").getText());

            assertFalse(boton("desactivar").isEnabled());
        });
    }

    @Test
    @DisplayName("Confirmar la desactivación realiza la baja lógica")
    void desactivarProtocolo() throws Exception {

        ProtocoloPrueba creado =
                crearProtocolo("Protocolo RX", 1L);

        enEdt(() -> {

            pulsar("filtrar");

            lista().setSelectedIndex(0);

            pulsar("desactivar");

            assertEquals(1, confirmacionesSolicitadas);

            assertEquals(1, lista().getModel().getSize());

            assertEquals(
                    "Protocolo RX | Radiografía | Inactivo",
                    lista().getModel().getElementAt(0));

            assertEquals(
                    List.of("Protocolo desactivado correctamente"),
                    mensajes);

            assertTrue(errores.isEmpty());
        });

        assertFalse(
                servicio.consultar(ADMIN, creado.getId())
                        .isActivo());
    }

    @ParameterizedTest
    @ValueSource(ints = {
            JOptionPane.NO_OPTION,
            JOptionPane.CLOSED_OPTION
    })
    @DisplayName("Cancelar o cerrar la confirmación conserva el protocolo")
    void cancelarDesactivacion(int respuesta)
            throws Exception {

        ProtocoloPrueba creado =
                crearProtocolo("Protocolo RX", 1L);

        confirmacion = respuesta;

        enEdt(() -> {

            pulsar("filtrar");

            lista().setSelectedIndex(0);

            pulsar("desactivar");

            assertEquals(1, confirmacionesSolicitadas);

            assertTrue(mensajes.isEmpty());

            assertTrue(errores.isEmpty());

            assertEquals(
                    "Protocolo RX | Radiografía | Activo",
                    lista().getModel().getElementAt(0));
        });

        assertTrue(
                servicio.consultar(ADMIN, creado.getId())
                        .isActivo());
    }

    @Test
    @DisplayName("Un protocolo inactivo no puede volver a desactivarse")
    void protocoloInactivo() throws Exception {

        ProtocoloPrueba creado =
                crearProtocolo("Protocolo RX", 1L);

        servicio.desactivar(ADMIN, creado.getId());

        enEdt(() -> {

            pulsar("filtrar");

            lista().setSelectedIndex(0);

            assertFalse(boton("desactivar").isEnabled());

            pulsar("desactivar");

            assertEquals(0, confirmacionesSolicitadas);

            assertTrue(mensajes.isEmpty());
        });
    }

    @Test
    @DisplayName("Un error del servicio al crear se muestra al usuario")
    void errorCreacion() throws Exception {

        servicio.fallarCreacion = true;

        enEdt(() -> {

            rellenarFormulario();

            pulsar("guardar");

            assertEquals(
                    List.of("Datos rechazados por el servicio"),
                    errores);

            assertTrue(mensajes.isEmpty());

            assertEquals(0, lista().getModel().getSize());

            assertEquals(
                    "Protocolo de TAC",
                    campo("nombre").getText());
        });

        assertTrue(servicio.listar(ADMIN, null, null).isEmpty());
    }

    @Test
    @DisplayName("Un error al modificar conserva el protocolo original")
    void errorModificacion() throws Exception {

        ProtocoloPrueba creado =
                crearProtocolo("Nombre original", 1L);

        servicio.fallarModificacion = true;

        enEdt(() -> {

            pulsar("filtrar");

            lista().setSelectedIndex(0);

            campo("nombre").setText("Nombre cambiado");

            pulsar("guardar");

            assertEquals(
                    List.of("El protocolo ya no existe"),
                    errores);

            assertTrue(mensajes.isEmpty());
        });

        assertEquals(
                "Nombre original",
                servicio.consultar(ADMIN, creado.getId())
                        .getNombre());
    }

    @Test
    @DisplayName("Una desactivación fallida conserva el protocolo activo")
    void errorDesactivacion() throws Exception {

        ProtocoloPrueba creado =
                crearProtocolo("Protocolo RX", 1L);

        servicio.fallarDesactivacion = true;

        enEdt(() -> {

            pulsar("filtrar");

            lista().setSelectedIndex(0);

            pulsar("desactivar");

            assertEquals(
                    List.of("No se puede desactivar el protocolo"),
                    errores);

            assertTrue(mensajes.isEmpty());
        });

        assertTrue(
                servicio.consultar(ADMIN, creado.getId())
                        .isActivo());
    }

    @Test
    @DisplayName("El servicio rechaza un tipo de prueba inexistente")
    void tipoInexistente() throws Exception {

        enEdt(() -> {

            abrirPantalla(
                    ADMIN,
                    List.of(new TipoPruebaOpcion(
                            50L, "Tipo inexistente", true)));

            campo("nombre").setText("Protocolo");
            campo("descripcion").setText("Descripción");

            pulsar("guardar");

            assertEquals(
                    List.of("El tipo de prueba seleccionado no existe"),
                    errores);

            assertTrue(mensajes.isEmpty());
        });

        assertTrue(servicio.listar(ADMIN, null, null).isEmpty());
    }

    @Test
    @DisplayName("Un tipo desconocido en el listado muestra su identificador")
    void tipoDesconocidoEnListado() throws Exception {

        crearProtocolo("Protocolo especial", 99L);

        enEdt(() -> {

            pulsar("filtrar");

            assertEquals(
                    "Protocolo especial | Tipo 99 | Activo",
                    lista().getModel().getElementAt(0));

            lista().setSelectedIndex(0);

            assertEquals(
                    "Protocolo especial",
                    campo("nombre").getText());
        });
    }

    @Test
    @DisplayName("Sin tipos activos no se permite crear un protocolo")
    void sinTiposActivos() throws Exception {

        enEdt(() -> {

            abrirPantalla(
                    ADMIN,
                    List.of(new TipoPruebaOpcion(
                            3L, "Resonancia", false)));

            assertEquals(0, combo("tipo").getItemCount());

            campo("nombre").setText("Protocolo");
            campo("descripcion").setText("Descripción");

            pulsar("guardar");

            assertTrue(errores.get(0).contains(
                    "El tipo de prueba es obligatorio"));

            assertTrue(mensajes.isEmpty());
        });
    }

    @ParameterizedTest
    @EnumSource(
            value = Rol.class,
            names = {"ADMINISTRADOR"},
            mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("Los usuarios no administradores solo pueden consultar")
    void usuarioSinPermisoDeGestion(Rol rol)
            throws Exception {

        crearProtocolo("Protocolo RX", 1L);

        enEdt(() -> {

            abrirPantalla(
                    new Usuario("usuario", rol),
                    TIPOS);

            assertFalse(boton("nuevo").isVisible());

            assertFalse(boton("guardar").isVisible());

            assertFalse(boton("desactivar").isVisible());

            assertEquals(1, lista().getModel().getSize());

            lista().setSelectedIndex(0);

            assertEquals(
                    "Protocolo RX",
                    campo("nombre").getText());

            assertFalse(boton("desactivar").isEnabled());
        });
    }

    @Test
    @DisplayName("Un usuario nulo no tiene permisos de gestión")
    void usuarioNulo() {

        assertFalse(
                PantallaProtocolosPrueba.puedeGestionar(null));
    }
}