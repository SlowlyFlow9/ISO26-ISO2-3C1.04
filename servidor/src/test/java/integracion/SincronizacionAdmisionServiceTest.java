package integracion;

import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import paciente.Paciente;
import paciente.PacientesRepositorioMemoria;
import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

class SincronizacionAdmisionServiceTest {

        private SistemasHospitalariosRepositorioMemoria sistemas;
        private PacientesRepositorioMemoria pacientes;
        private SincronizacionAdmisionService servicio;
        private ClienteFalso cliente;

        private static final Usuario ADMIN = new Usuario("administrador", Rol.ADMINISTRADOR);

        private static class ClienteFalso extends AdmisionClienteHttp {

                List<DatosPacienteAdmision> datos = List.of();
                boolean fallo;
                int consultas;

                @Override
                public List<DatosPacienteAdmision> consultar(
                                SistemaHospitalario sistema)
                                throws AdmisionException {

                        consultas++;

                        if (fallo) {
                                throw new AdmisionException(
                                                502, "Error de conexión");
                        }

                        return datos;
                }
        }

        @BeforeEach
        void preparar() {

                sistemas = new SistemasHospitalariosRepositorioMemoria();
                pacientes = new PacientesRepositorioMemoria();
                cliente = new ClienteFalso();

                sistemas.guardar(new SistemaHospitalario(
                                0, "Admisión", "ADMISION",
                                "http://127.0.0.1:9000", true));

                servicio = new SincronizacionAdmisionService(
                                sistemas, pacientes, cliente);
        }

        private DatosPacienteAdmision datos(
                        String dni, String nombre, String tarjeta) {

                return new DatosPacienteAdmision(
                                nombre,
                                "Paciente Prueba",
                                dni,
                                "1990-01-01",
                                "600123456",
                                "prueba@example.org",
                                "Dirección de prueba",
                                tarjeta);
        }

        @Test
        void incorporaPacienteNuevo() throws Exception {

                cliente.datos = List.of(
                                datos("12345678A", "Ana", "T001"));

                var resultado = servicio.sincronizarPacientes(ADMIN);

                assertEquals(1, resultado.incorporados());
                assertEquals(0, resultado.actualizados());
                assertEquals(0, resultado.sinCambios());

                Paciente paciente = pacientes.buscarPorDni(
                                "12345678A").orElseThrow();

                assertEquals("Ana", paciente.getNombre());
                assertNotNull(paciente.getId());
                assertEquals(LocalDate.now(), paciente.getFechaAlta());
                assertTrue(paciente.isActivo());
        }

        @Test
        void sincronizacionRepetidaNoDuplicaPacientes()
                        throws Exception {

                cliente.datos = List.of(
                                datos("12345678A", "Ana", "T001"));

                servicio.sincronizarPacientes(ADMIN);

                var resultado = servicio.sincronizarPacientes(ADMIN);

                assertEquals(0, resultado.incorporados());
                assertEquals(0, resultado.actualizados());
                assertEquals(1, resultado.sinCambios());
                assertEquals(1, pacientes.todos().size());
        }

        @Test
        void actualizaPacienteConservandoIdentificador()
                        throws Exception {

                cliente.datos = List.of(
                                datos("12345678A", "Ana", "T001"));

                servicio.sincronizarPacientes(ADMIN);

                Long id = pacientes.todos().getFirst().getId();

                cliente.datos = List.of(
                                datos("12345678A", "María", "T001"));

                var resultado = servicio.sincronizarPacientes(ADMIN);

                assertEquals(1, resultado.actualizados());

                Paciente actualizado = pacientes.todos().getFirst();

                assertEquals(id, actualizado.getId());
                assertEquals("María", actualizado.getNombre());
                assertEquals(1, pacientes.modificaciones(id).size());
        }

        @Test
        void conservaEstadoInactivoYFechaAlta()
                        throws Exception {

                cliente.datos = List.of(
                                datos("12345678A", "Ana", "T001"));

                servicio.sincronizarPacientes(ADMIN);

                Paciente original = pacientes.todos().getFirst();

                original.setActivo(false);
                original.setFechaAlta(LocalDate.of(2020, 1, 1));

                pacientes.guardar(original);

                cliente.datos = List.of(
                                datos("12345678A", "María", "T001"));

                servicio.sincronizarPacientes(ADMIN);

                Paciente actualizado = pacientes.todos().getFirst();

                assertFalse(actualizado.isActivo());

                assertEquals(
                                LocalDate.of(2020, 1, 1),
                                actualizado.getFechaAlta());
        }

        @Test
        void admiteListaVacia() throws Exception {

                assertEquals(
                                new ResultadoSincronizacionAdmision(0, 0, 0),
                                servicio.sincronizarPacientes(ADMIN));
        }

        @Test
        void rechazaUsuarioSinPermisos() {

                Usuario administrativo = new Usuario(
                                "administrativo",
                                Rol.PERSONAL_ADMINISTRATIVO);

                assertThrows(
                                SinPermisoException.class,
                                () -> servicio.sincronizarPacientes(administrativo));

                assertEquals(0, cliente.consultas);
        }

        @Test
        void rechazaUsuarioNulo() {

                assertThrows(
                                SinPermisoException.class,
                                () -> servicio.sincronizarPacientes(null));
        }

        @Test
        void rechazaAusenciaDeSistemaActivo() {

                servicio = new SincronizacionAdmisionService(
                                new SistemasHospitalariosRepositorioMemoria(),
                                pacientes,
                                cliente);

                AdmisionException error = assertThrows(
                                AdmisionException.class,
                                () -> servicio.sincronizarPacientes(ADMIN));

                assertEquals(503, error.getEstado());
        }

        @Test
        void ignoraSistemasInactivosYOtrosTipos() {

                SistemasHospitalariosRepositorioMemoria otros = new SistemasHospitalariosRepositorioMemoria();

                otros.guardar(new SistemaHospitalario(
                                0, "Admisión", "ADMISION",
                                "http://127.0.0.1:9000", false));

                otros.guardar(new SistemaHospitalario(
                                0, "RIS", "RIS",
                                "http://127.0.0.1:9001", true));

                servicio = new SincronizacionAdmisionService(
                                otros, pacientes, cliente);

                AdmisionException error = assertThrows(
                                AdmisionException.class,
                                () -> servicio.sincronizarPacientes(ADMIN));

                assertEquals(503, error.getEstado());
                assertEquals(0, cliente.consultas);
        }

        @Test
        void admiteTipoAdmisionConTilde() throws Exception {

                SistemasHospitalariosRepositorioMemoria otros = new SistemasHospitalariosRepositorioMemoria();

                otros.guardar(new SistemaHospitalario(
                                0, "Admisión", "ADMISIÓN",
                                "http://127.0.0.1:9000", true));

                servicio = new SincronizacionAdmisionService(
                                otros, pacientes, cliente);

                assertEquals(
                                new ResultadoSincronizacionAdmision(0, 0, 0),
                                servicio.sincronizarPacientes(ADMIN));
        }

        @Test
        void falloDeComunicacionNoModificaPacientes() {

                cliente.fallo = true;

                assertThrows(
                                AdmisionException.class,
                                () -> servicio.sincronizarPacientes(ADMIN));

                assertTrue(pacientes.todos().isEmpty());
        }

        @Test
        void rechazaDniIncorrectoSinGuardarParcialmente() {

                cliente.datos = List.of(
                                datos("12345678A", "Ana", "T001"),
                                datos("INCORRECTO", "Luis", "T002"));

                assertThrows(
                                AdmisionException.class,
                                () -> servicio.sincronizarPacientes(ADMIN));

                assertTrue(pacientes.todos().isEmpty());
        }

        @Test
        void rechazaPacientesDuplicados() {

                cliente.datos = List.of(
                                datos("12345678A", "Ana", "T001"),
                                datos("12345678a", "Luis", "T002"));

                assertThrows(
                                AdmisionException.class,
                                () -> servicio.sincronizarPacientes(ADMIN));

                assertTrue(pacientes.todos().isEmpty());
        }

        @Test
        void rechazaTarjetasDuplicadas() {

                cliente.datos = List.of(
                                datos("12345678A", "Ana", "T001"),
                                datos("87654321B", "Luis", "t001"));

                assertThrows(
                                AdmisionException.class,
                                () -> servicio.sincronizarPacientes(ADMIN));

                assertTrue(pacientes.todos().isEmpty());
        }

        @Test
        void rechazaTarjetaDeOtroPaciente() throws Exception {

                cliente.datos = List.of(
                                datos("12345678A", "Ana", "T001"));

                servicio.sincronizarPacientes(ADMIN);

                cliente.datos = List.of(
                                datos("87654321B", "Luis", "T001"));

                AdmisionException error = assertThrows(
                                AdmisionException.class,
                                () -> servicio.sincronizarPacientes(ADMIN));

                assertEquals(409, error.getEstado());
                assertEquals(1, pacientes.todos().size());
        }

        @Test
        void rechazaPacienteNulo() {

                cliente.datos = Arrays.asList(
                                datos("12345678A", "Ana", "T001"),
                                null);

                assertThrows(
                                AdmisionException.class,
                                () -> servicio.sincronizarPacientes(ADMIN));

                assertTrue(pacientes.todos().isEmpty());
        }

        @Test
        void rechazaRespuestaNula() {

                cliente.datos = null;

                assertThrows(
                                AdmisionException.class,
                                () -> servicio.sincronizarPacientes(ADMIN));
        }

        @Test
        void rechazaFechaInvalida() {

                cliente.datos = List.of(
                                new DatosPacienteAdmision(
                                                "Ana", "Prueba", "12345678A",
                                                "fecha-invalida", "600123456",
                                                null, null, null));

                assertThrows(
                                AdmisionException.class,
                                () -> servicio.sincronizarPacientes(ADMIN));

                assertTrue(pacientes.todos().isEmpty());
        }

        @Test
        void rechazaFechaAusente() {

                cliente.datos = List.of(
                                new DatosPacienteAdmision(
                                                "Ana", "Prueba", "12345678A",
                                                null, "600123456",
                                                null, null, null));

                assertThrows(
                                AdmisionException.class,
                                () -> servicio.sincronizarPacientes(ADMIN));

                assertTrue(pacientes.todos().isEmpty());
        }

        @Test
        void admiteCamposOpcionalesVacios() throws Exception {

                cliente.datos = List.of(
                                new DatosPacienteAdmision(
                                                " Ana ", " Prueba ", "12345678A",
                                                "1990-01-01", "600123456",
                                                "", " ", null));

                servicio.sincronizarPacientes(ADMIN);

                Paciente paciente = pacientes.todos().getFirst();

                assertEquals("Ana", paciente.getNombre());
                assertNull(paciente.getEmail());
                assertNull(paciente.getDireccion());
                assertNull(paciente.getNumeroTarjetaSanitaria());
        }

        @Test
        void contabilizaDistintosResultadosEnUnLote()
                        throws Exception {

                cliente.datos = List.of(
                                datos("12345678A", "Ana", "T001"),
                                datos("87654321B", "Luis", "T002"));

                servicio.sincronizarPacientes(ADMIN);

                cliente.datos = List.of(
                                datos("12345678A", "Ana", "T001"),
                                datos("87654321B", "Pedro", "T002"),
                                datos("11111111C", "Lucía", "T003"));

                assertEquals(
                                new ResultadoSincronizacionAdmision(1, 1, 1),
                                servicio.sincronizarPacientes(ADMIN));
        }

        @Test
        void loteInvalidoNoModificaPacienteExistente()
                        throws Exception {

                cliente.datos = List.of(
                                datos("12345678A", "Ana", "T001"));

                servicio.sincronizarPacientes(ADMIN);

                cliente.datos = List.of(
                                datos("12345678A", "María", "T001"),
                                datos("DNI-INVALIDO", "Luis", "T002"));

                assertThrows(
                                AdmisionException.class,
                                () -> servicio.sincronizarPacientes(ADMIN));

                Paciente paciente = pacientes.todos().getFirst();

                assertEquals("Ana", paciente.getNombre());
                assertTrue(pacientes.modificaciones(
                                paciente.getId()).isEmpty());
        }

        @Test
        void conservaDatosOpcionalesCuandoAdmisionNoLosEnvia()
                        throws Exception {

                cliente.datos = List.of(
                                datos("12345678A", "Ana", "T001"));

                servicio.sincronizarPacientes(ADMIN);

                Long id = pacientes.todos().getFirst().getId();

                cliente.datos = List.of(
                                new DatosPacienteAdmision(
                                                "María",
                                                "Paciente Prueba",
                                                "12345678A",
                                                "1990-01-01",
                                                "600123456",
                                                null,
                                                null,
                                                null));

                var resultado = servicio.sincronizarPacientes(ADMIN);

                assertEquals(0, resultado.incorporados());
                assertEquals(1, resultado.actualizados());
                assertEquals(0, resultado.sinCambios());

                Paciente actualizado = pacientes.todos().getFirst();

                assertEquals(id, actualizado.getId());
                assertEquals("María", actualizado.getNombre());
                assertEquals("prueba@example.org", actualizado.getEmail());
                assertEquals("Dirección de prueba", actualizado.getDireccion());
                assertEquals("T001", actualizado.getNumeroTarjetaSanitaria());

                assertEquals(1, pacientes.modificaciones(id).size());
        }

        @Test
        void ausenciaDeDatosOpcionalesNoGeneraModificacion()
                        throws Exception {

                cliente.datos = List.of(
                                datos("12345678A", "Ana", "T001"));

                servicio.sincronizarPacientes(ADMIN);

                Long id = pacientes.todos().getFirst().getId();

                cliente.datos = List.of(
                                new DatosPacienteAdmision(
                                                "Ana",
                                                "Paciente Prueba",
                                                "12345678A",
                                                "1990-01-01",
                                                "600123456",
                                                null,
                                                null,
                                                null));

                var resultado = servicio.sincronizarPacientes(ADMIN);

                assertEquals(0, resultado.incorporados());
                assertEquals(0, resultado.actualizados());
                assertEquals(1, resultado.sinCambios());

                Paciente paciente = pacientes.todos().getFirst();

                assertEquals("prueba@example.org", paciente.getEmail());
                assertEquals("Dirección de prueba", paciente.getDireccion());
                assertEquals("T001", paciente.getNumeroTarjetaSanitaria());

                assertTrue(pacientes.modificaciones(id).isEmpty());
        }

}