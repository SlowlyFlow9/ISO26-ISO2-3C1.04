package agenda;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

class PantallaAgendasMedicasTest {

    private static final Usuario PERSONAL =
            new Usuario(
                    "personal",
                    Rol.PERSONAL_ADMINISTRATIVO);

    private ServicioPruebas servicio;

    private PantallaAgendasMedicas pantalla;

    private final List<String> mensajes =
            new ArrayList<>();

    private final List<String> errores =
            new ArrayList<>();

    private static class ServicioPruebas
            extends AgendasServiceSimulado {

        private boolean fallarListado;
        private boolean fallarEliminacion;

        @Override
        public List<AgendaMedica> listar(
                Usuario usuario,
                Long medicoId,
                LocalDate fecha,
                Boolean activo)
                throws SinPermisoException {

            if (fallarListado) {

                throw new SinPermisoException(
                        "Error al consultar agendas");
            }

            return super.listar(
                    usuario, medicoId, fecha, activo);
        }

        @Override
        public void eliminar(
                Usuario usuario,
                long id)
                throws SinPermisoException,
                AgendaNoEncontradaException {

            if (fallarEliminacion) {

                throw new AgendaNoEncontradaException(
                        "La agenda ya no existe");
            }

            super.eliminar(usuario, id);
        }
    }

    @BeforeEach
    void preparar() throws Exception {

        servicio = new ServicioPruebas();

        SwingUtilities.invokeAndWait(() -> {

            pantalla = new PantallaAgendasMedicas(
                    servicio,
                    PERSONAL,
                    mensajes::add,
                    errores::add);
        });
    }

    private AgendaMedica datosValidos() {

        AgendaMedica agenda = new AgendaMedica();

        agenda.setMedicoId(1L);
        agenda.setFecha(LocalDate.of(2026, 12, 3));
        agenda.setHoraInicio(LocalTime.of(8, 0));
        agenda.setHoraFin(LocalTime.of(15, 0));
        agenda.setObservaciones("Consulta general");

        return agenda;
    }

    private void rellenarFormulario() {

        campo("medicoId").setText("1");
        campo("fecha").setText("2026-12-03");
        campo("horaInicio").setText("08:00");
        campo("horaFin").setText("15:00");
        campo("observaciones").setText("Consulta general");
    }

    private JTextField campo(String nombre) {

        return buscar(
                pantalla,
                nombre,
                JTextField.class);
    }

    private JTable tabla() {

        return buscar(
                pantalla,
                "tabla",
                JTable.class);
    }

    private void pulsar(String nombre) {

        buscar(
                pantalla,
                nombre,
                JButton.class).doClick(0);
    }

    private static <T extends Component> T buscar(
            Container contenedor,
            String nombre,
            Class<T> tipo) {

        for (Component componente
                : contenedor.getComponents()) {

            if (nombre.equals(componente.getName())
                    && tipo.isInstance(componente)) {

                return tipo.cast(componente);
            }

            if (componente instanceof Container hijo) {

                T encontrado =
                        buscar(hijo, nombre, tipo);

                if (encontrado != null) {

                    return encontrado;
                }
            }
        }

        return null;
    }

    @Test
    @DisplayName("La pantalla carga un listado vacío si no existen agendas")
    void listadoInicialVacio() throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            assertNotNull(tabla());

            assertEquals(0, tabla().getRowCount());

            assertTrue(errores.isEmpty());
        });
    }

    @Test
    @DisplayName("El constructor habitual muestra las agendas existentes")
    void constructorHabitual() throws Exception {

        AgendaMedica creada =
                servicio.crear(PERSONAL, datosValidos());

        SwingUtilities.invokeAndWait(() -> {

            pantalla = new PantallaAgendasMedicas(
                    servicio, PERSONAL);

            assertEquals(1, tabla().getRowCount());

            assertEquals(
                    creada.getId(),
                    tabla().getValueAt(0, 0));
        });
    }

    @Test
    @DisplayName("Actualizar carga todas las agendas del servicio")
    void actualizarListado() throws Exception {

        AgendaMedica primera =
                servicio.crear(PERSONAL, datosValidos());

        AgendaMedica otrosDatos = datosValidos();

        otrosDatos.setMedicoId(2L);

        AgendaMedica segunda =
                servicio.crear(PERSONAL, otrosDatos);

        SwingUtilities.invokeAndWait(() -> {

            pulsar("actualizar");

            assertAll(
                    () -> assertEquals(
                            2, tabla().getRowCount()),
                    () -> assertEquals(
                            primera.getId(),
                            tabla().getValueAt(0, 0)),
                    () -> assertEquals(
                            segunda.getId(),
                            tabla().getValueAt(1, 0)),
                    () -> assertEquals(
                            2L,
                            tabla().getValueAt(1, 1))
            );

            assertTrue(errores.isEmpty());
        });
    }

    @Test
    @DisplayName("Actualizar varias veces no duplica las agendas")
    void actualizarSinDuplicados() throws Exception {

        servicio.crear(PERSONAL, datosValidos());

        SwingUtilities.invokeAndWait(() -> {

            pulsar("actualizar");
            pulsar("actualizar");

            assertEquals(1, tabla().getRowCount());
        });
    }

    @Test
    @DisplayName("Crear una agenda válida actualiza el listado")
    void crearAgenda() throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            rellenarFormulario();

            pulsar("crear");

            assertAll(
                    () -> assertEquals(
                            1, tabla().getRowCount()),
                    () -> assertEquals(
                            1L, tabla().getValueAt(0, 0)),
                    () -> assertEquals(
                            1L, tabla().getValueAt(0, 1)),
                    () -> assertEquals(
                            LocalDate.of(2026, 12, 3),
                            tabla().getValueAt(0, 2)),
                    () -> assertEquals(
                            LocalTime.of(8, 0),
                            tabla().getValueAt(0, 3)),
                    () -> assertEquals(
                            LocalTime.of(15, 0),
                            tabla().getValueAt(0, 4)),
                    () -> assertEquals(
                            true,
                            tabla().getValueAt(0, 5)),
                    () -> assertEquals(
                            List.of("Agenda creada correctamente"),
                            mensajes),
                    () -> assertTrue(errores.isEmpty())
            );
        });

        AgendaMedica creada =
                servicio.consultar(PERSONAL, 1L);

        assertEquals(
                "Consulta general",
                creada.getObservaciones());
    }

    @ParameterizedTest
    @CsvSource({
            "medicoId, abc",
            "medicoId, ''",
            "fecha, incorrecta",
            "fecha, 2026-02-30",
            "horaInicio, 25:00",
            "horaFin, incorrecta"
    })
    @DisplayName("Los formatos incorrectos impiden crear una agenda")
    void formatoIncorrecto(
            String nombreCampo,
            String valor) throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            rellenarFormulario();

            campo(nombreCampo).setText(valor);

            pulsar("crear");

            assertEquals(0, tabla().getRowCount());

            assertEquals(1, errores.size());

            assertTrue(mensajes.isEmpty());
        });

        assertTrue(
                servicio.listar(
                        PERSONAL, null, null, null)
                        .isEmpty());
    }

    @ParameterizedTest
    @CsvSource({
            "medicoId, 0",
            "medicoId, -1",
            "horaFin, 08:00",
            "horaFin, 07:00"
    })
    @DisplayName("Los datos inválidos son rechazados por el servicio")
    void datosInvalidos(
            String nombreCampo,
            String valor) throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            rellenarFormulario();

            campo(nombreCampo).setText(valor);

            pulsar("crear");

            assertEquals(1, errores.size());

            assertEquals(0, tabla().getRowCount());

            assertTrue(mensajes.isEmpty());
        });

        assertTrue(
                servicio.listar(
                        PERSONAL, null, null, null)
                        .isEmpty());
    }

    @Test
    @DisplayName("Modificar una agenda conserva su ID y actualiza sus datos")
    void modificarAgenda() throws Exception {

        AgendaMedica creada =
                servicio.crear(PERSONAL, datosValidos());

        SwingUtilities.invokeAndWait(() -> {

            pulsar("actualizar");

            tabla().setRowSelectionInterval(0, 0);

            rellenarFormulario();

            campo("medicoId").setText("2");
            campo("fecha").setText("2026-12-04");
            campo("horaInicio").setText("09:00");
            campo("horaFin").setText("14:00");
            campo("observaciones").setText("Horario modificado");

            pulsar("modificar");

            assertAll(
                    () -> assertEquals(
                            1, tabla().getRowCount()),
                    () -> assertEquals(
                            creada.getId(),
                            tabla().getValueAt(0, 0)),
                    () -> assertEquals(
                            2L,
                            tabla().getValueAt(0, 1)),
                    () -> assertEquals(
                            LocalDate.of(2026, 12, 4),
                            tabla().getValueAt(0, 2)),
                    () -> assertEquals(
                            LocalTime.of(9, 0),
                            tabla().getValueAt(0, 3)),
                    () -> assertEquals(
                            LocalTime.of(14, 0),
                            tabla().getValueAt(0, 4)),
                    () -> assertEquals(
                            List.of("Agenda modificada correctamente"),
                            mensajes),
                    () -> assertTrue(errores.isEmpty())
            );
        });

        AgendaMedica modificada =
                servicio.consultar(
                        PERSONAL, creada.getId());

        assertEquals(
                "Horario modificado",
                modificada.getObservaciones());
    }

    @Test
    @DisplayName("Modificar sin seleccionar una agenda muestra un error")
    void modificarSinSeleccion() throws Exception {

        servicio.crear(PERSONAL, datosValidos());

        SwingUtilities.invokeAndWait(() -> {

            pulsar("actualizar");

            rellenarFormulario();

            pulsar("modificar");

            assertEquals(
                    List.of("Seleccione una agenda"),
                    errores);

            assertTrue(mensajes.isEmpty());
        });
    }

    @Test
    @DisplayName("Una modificación inválida conserva los datos originales")
    void modificarDatosInvalidos() throws Exception {

        AgendaMedica creada =
                servicio.crear(PERSONAL, datosValidos());

        SwingUtilities.invokeAndWait(() -> {

            pulsar("actualizar");

            tabla().setRowSelectionInterval(0, 0);

            rellenarFormulario();

            campo("horaFin").setText("07:00");

            pulsar("modificar");

            assertEquals(1, errores.size());

            assertTrue(mensajes.isEmpty());

            assertEquals(
                    LocalTime.of(15, 0),
                    tabla().getValueAt(0, 4));
        });

        AgendaMedica consultada =
                servicio.consultar(
                        PERSONAL, creada.getId());

        assertEquals(
                LocalTime.of(15, 0),
                consultada.getHoraFin());
    }

    @Test
    @DisplayName("Eliminar una agenda realiza su baja lógica")
    void eliminarAgenda() throws Exception {

        AgendaMedica creada =
                servicio.crear(PERSONAL, datosValidos());

        SwingUtilities.invokeAndWait(() -> {

            pulsar("actualizar");

            tabla().setRowSelectionInterval(0, 0);

            pulsar("eliminar");

            assertAll(
                    () -> assertEquals(
                            1, tabla().getRowCount()),
                    () -> assertEquals(
                            creada.getId(),
                            tabla().getValueAt(0, 0)),
                    () -> assertEquals(
                            false,
                            tabla().getValueAt(0, 5)),
                    () -> assertEquals(
                            List.of("Agenda eliminada correctamente"),
                            mensajes),
                    () -> assertTrue(errores.isEmpty())
            );
        });

        assertFalse(
                servicio.consultar(
                        PERSONAL, creada.getId())
                        .isActivo());
    }

    @Test
    @DisplayName("Eliminar sin seleccionar una agenda muestra un error")
    void eliminarSinSeleccion() throws Exception {

        servicio.crear(PERSONAL, datosValidos());

        SwingUtilities.invokeAndWait(() -> {

            pulsar("actualizar");

            pulsar("eliminar");

            assertEquals(
                    List.of("Seleccione una agenda"),
                    errores);

            assertTrue(mensajes.isEmpty());
        });
    }

    @Test
    @DisplayName("Una eliminación fallida conserva la agenda activa")
    void errorEliminar() throws Exception {

        AgendaMedica creada =
                servicio.crear(PERSONAL, datosValidos());

        servicio.fallarEliminacion = true;

        SwingUtilities.invokeAndWait(() -> {

            pulsar("actualizar");

            tabla().setRowSelectionInterval(0, 0);

            pulsar("eliminar");

            assertEquals(
                    List.of("La agenda ya no existe"),
                    errores);

            assertTrue(mensajes.isEmpty());

            assertEquals(
                    true,
                    tabla().getValueAt(0, 5));
        });

        assertTrue(
                servicio.consultar(
                        PERSONAL, creada.getId())
                        .isActivo());
    }

    @Test
    @DisplayName("Un error al actualizar conserva el listado anterior")
    void errorActualizar() throws Exception {

        servicio.crear(PERSONAL, datosValidos());

        SwingUtilities.invokeAndWait(() -> {

            pulsar("actualizar");

            servicio.fallarListado = true;

            pulsar("actualizar");

            assertEquals(
                    List.of("Error al consultar agendas"),
                    errores);

            assertEquals(1, tabla().getRowCount());
        });
    }

    @ParameterizedTest
    @EnumSource(
            value = Rol.class,
            names = {"PERSONAL_ADMINISTRATIVO"},
            mode = EnumSource.Mode.EXCLUDE)
    @DisplayName("Los usuarios no autorizados no pueden consultar ni crear agendas")
    void usuarioSinPermiso(Rol rol) throws Exception {

        servicio.crear(PERSONAL, datosValidos());

        SwingUtilities.invokeAndWait(() -> {

            Usuario usuario = new Usuario("usuario", rol);

            pantalla = new PantallaAgendasMedicas(
                    servicio,
                    usuario,
                    mensajes::add,
                    errores::add);

            assertEquals(0, tabla().getRowCount());

            assertEquals(1, errores.size());

            rellenarFormulario();

            pulsar("crear");

            assertEquals(2, errores.size());

            assertTrue(mensajes.isEmpty());

            assertEquals(0, tabla().getRowCount());
        });

        assertEquals(
                1,
                servicio.listar(
                        PERSONAL, null, null, null)
                        .size());
    }
}