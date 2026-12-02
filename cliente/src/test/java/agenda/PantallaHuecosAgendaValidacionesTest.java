package agenda;

import static org.junit.jupiter.api.Assertions.*;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.time.LocalTime;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;

import paciente.Rol;
import paciente.Usuario;

/**
 * CU29 - Pruebas adicionales de las validaciones
 * y la seleccion de huecos de la pantalla.
 */
class PantallaHuecosAgendaValidacionesTest {

    private static final Usuario ADMINISTRATIVO =
            new Usuario("Administrativo",
                    Rol.PERSONAL_ADMINISTRATIVO);

    // Servicio sencillo para construir la pantalla.
    private static class ServicioFalso
            implements HuecosAgendaService {

        @Override
        public HuecoAgenda crear(
                Usuario usuario, HuecoAgenda datos) {
            return datos;
        }

        @Override
        public List<HuecoAgenda> listarPorAgenda(
                Usuario usuario, long agendaId) {
            return List.of();
        }

        @Override
        public HuecoAgenda bloquear(
                Usuario usuario, long id) {
            return new HuecoAgenda();
        }

        @Override
        public HuecoAgenda liberar(
                Usuario usuario, long id) {
            return new HuecoAgenda();
        }
    }

    private PantallaHuecosAgenda crearPantalla() {
        return new PantallaHuecosAgenda(
                new ServicioFalso(), ADMINISTRATIVO);
    }

    // Acceder a un campo privado de la pantalla.
    private <T> T campo(
            PantallaHuecosAgenda pantalla,
            String nombre,
            Class<T> tipo) {

        try {
            Field atributo = PantallaHuecosAgenda.class
                    .getDeclaredField(nombre);

            atributo.setAccessible(true);

            return tipo.cast(atributo.get(pantalla));

        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    // Ejecutar un metodo privado de la pantalla.
    private Object ejecutar(
            PantallaHuecosAgenda pantalla,
            String nombre,
            Class<?>[] tipos,
            Object... argumentos) {

        try {
            Method metodo = PantallaHuecosAgenda.class
                    .getDeclaredMethod(nombre, tipos);

            metodo.setAccessible(true);

            return metodo.invoke(pantalla, argumentos);

        } catch (InvocationTargetException e) {

            if (e.getCause() instanceof RuntimeException error) {
                throw error;
            }

            throw new AssertionError(e.getCause());

        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private Object ejecutar(
            PantallaHuecosAgenda pantalla,
            String nombre) {

        return ejecutar(
                pantalla, nombre, new Class<?>[0]);
    }

    // 1. Identificadores que no son numeros.
    @Test
    void rechazarIdentificadorNoNumerico() throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            var pantalla = crearPantalla();

            JTextField id = campo(
                    pantalla, "campoAgendaId",
                    JTextField.class);

            id.setText("abc");

            assertThrows(IllegalArgumentException.class,
                    () -> ejecutar(pantalla, "leerAgendaId"));

            id.setText("");

            assertThrows(IllegalArgumentException.class,
                    () -> ejecutar(pantalla, "leerAgendaId"));
        });
    }

    // 2. Identificadores que no son positivos.
    @Test
    void rechazarIdentificadorNoPositivo() throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            var pantalla = crearPantalla();

            JTextField id = campo(
                    pantalla, "campoAgendaId",
                    JTextField.class);

            id.setText("-3");

            assertThrows(IllegalArgumentException.class,
                    () -> ejecutar(pantalla, "leerAgendaId"));

            id.setText("0");

            assertThrows(IllegalArgumentException.class,
                    () -> ejecutar(pantalla, "leerAgendaId"));
        });
    }

    // 3. Identificador correcto.
    @Test
    void aceptarIdentificadorValido() throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            var pantalla = crearPantalla();

            JTextField id = campo(
                    pantalla, "campoAgendaId",
                    JTextField.class);

            id.setText(" 5 ");

            long resultado = (long)
                    ejecutar(pantalla, "leerAgendaId");

            assertEquals(5L, resultado);
        });
    }

    // 4. Formulario con datos correctos.
    @Test
    void leerFormularioValido() throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            var pantalla = crearPantalla();

            campo(pantalla, "campoAgendaId",
                    JTextField.class).setText("5");

            campo(pantalla, "campoHoraInicio",
                    JTextField.class).setText("09:00");

            campo(pantalla, "campoHoraFin",
                    JTextField.class).setText("09:30");

            HuecoAgenda resultado = (HuecoAgenda)
                    ejecutar(pantalla, "leerFormulario");

            assertEquals(5L, resultado.getAgendaId());

            assertEquals(LocalTime.of(9, 0),
                    resultado.getHoraInicio());

            assertEquals(LocalTime.of(9, 30),
                    resultado.getHoraFin());
        });
    }

    // 5. Horas con formato incorrecto.
    @Test
    void rechazarHorasIncorrectas() throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            var pantalla = crearPantalla();

            campo(pantalla, "campoAgendaId",
                    JTextField.class).setText("5");

            JTextField inicio = campo(
                    pantalla, "campoHoraInicio",
                    JTextField.class);

            JTextField fin = campo(
                    pantalla, "campoHoraFin",
                    JTextField.class);

            inicio.setText("nueve");
            fin.setText("09:30");

            assertThrows(IllegalArgumentException.class,
                    () -> ejecutar(pantalla, "leerFormulario"));

            inicio.setText("09:00");
            fin.setText("incorrecta");

            assertThrows(IllegalArgumentException.class,
                    () -> ejecutar(pantalla, "leerFormulario"));
        });
    }

    // 6. La hora de fin debe ser posterior.
    @Test
    void rechazarOrdenIncorrectoDeHoras() throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            var pantalla = crearPantalla();

            campo(pantalla, "campoAgendaId",
                    JTextField.class).setText("5");

            campo(pantalla, "campoHoraInicio",
                    JTextField.class).setText("10:00");

            JTextField fin = campo(
                    pantalla, "campoHoraFin",
                    JTextField.class);

            fin.setText("09:00");

            assertThrows(IllegalArgumentException.class,
                    () -> ejecutar(pantalla, "leerFormulario"));

            fin.setText("10:00");

            assertThrows(IllegalArgumentException.class,
                    () -> ejecutar(pantalla, "leerFormulario"));
        });
    }

    // 7. Seleccion de huecos en la tabla.
    @Test
    void comprobarSeleccionDeHueco() throws Exception {

        SwingUtilities.invokeAndWait(() -> {

            var pantalla = crearPantalla();

            JTable tabla = campo(
                    pantalla, "tabla", JTable.class);

            JButton bloquear = campo(
                    pantalla, "botonBloquear", JButton.class);

            JButton liberar = campo(
                    pantalla, "botonLiberar", JButton.class);

            //sin seleccion, no se puede bloquear ni liberar
            assertFalse(bloquear.isEnabled());
            assertFalse(liberar.isEnabled());

            assertThrows(IllegalArgumentException.class,
                    () -> ejecutar(pantalla, "idSeleccionado"));

            //Simulamos un hueco disponible.
            HuecoAgenda hueco = new HuecoAgenda();

            hueco.setId(7L);
            hueco.setAgendaId(5L);
            hueco.setHoraInicio(LocalTime.of(9, 0));
            hueco.setHoraFin(LocalTime.of(9, 30));
            hueco.setBloqueado(false);

            ejecutar(
                    pantalla,
                    "mostrarHuecos",
                    new Class<?>[] {List.class},
                    List.of(hueco));

            // Seleccionar el hueco.
            tabla.setRowSelectionInterval(0, 0);

            assertTrue(bloquear.isEnabled());
            assertTrue(liberar.isEnabled());

            long id = (long)
                    ejecutar(pantalla, "idSeleccionado");

            assertEquals(7L, id);
        });
    }
}
