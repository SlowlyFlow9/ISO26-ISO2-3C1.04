package integracion;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

import paciente.ControlAcceso;
import paciente.Paciente;
import paciente.PacientesRepositorio;
import paciente.PacientesServiceImpl;
import paciente.RegistroModificacion;
import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

/** Lógica de sincronización de los pacientes con admisión (CU47). */
public class SincronizacionAdmisionService {

    private final SistemasHospitalariosRepositorio sistemas;
    private final PacientesRepositorio pacientes;
    private final AdmisionClienteHttp clienteAdmision;

    public SincronizacionAdmisionService(
            SistemasHospitalariosRepositorio sistemas,
            PacientesRepositorio pacientes,
            AdmisionClienteHttp clienteAdmision) {

        this.sistemas = Objects.requireNonNull(sistemas);
        this.pacientes = Objects.requireNonNull(pacientes);
        this.clienteAdmision = Objects.requireNonNull(clienteAdmision);
    }

    public synchronized ResultadoSincronizacionAdmision sincronizarPacientes(
            Usuario usuario)
            throws SinPermisoException, AdmisionException {

        ControlAcceso.exigir(usuario, Rol.ADMINISTRADOR);

        SistemaHospitalario admision = sistemas.todos().stream()
                .filter(s -> s.activo()
                        && ("ADMISION".equalsIgnoreCase(s.tipo())
                                || "ADMISIÓN".equalsIgnoreCase(s.tipo())))
                .min(Comparator.comparingLong(SistemaHospitalario::id))
                .orElseThrow(() -> new AdmisionException(
                        503,
                        "No hay ningún sistema de admisión activo"));

        List<DatosPacienteAdmision> recibidos = clienteAdmision.consultar(admision);

        synchronized (pacientes) {

            // Validamos todos los pacientes antes de guardar ninguno.
            List<Paciente> validados = validarLote(recibidos);

            int incorporados = 0;
            int actualizados = 0;
            int sinCambios = 0;

            for (Paciente datos : validados) {

                Paciente existente = pacientes
                        .buscarPorDni(datos.getDni())
                        .orElse(null);

                //Conservar los datos opcionales existentes cuando admisión no los proporciona
                if (existente != null) {
                    if (datos.getEmail() == null) {
                        datos.setEmail(existente.getEmail());
                    }

                    if (datos.getDireccion() == null) {
                        datos.setDireccion(existente.getDireccion());
                    }

                    if (datos.getNumeroTarjetaSanitaria() == null) {
                        datos.setNumeroTarjetaSanitaria(
                                existente.getNumeroTarjetaSanitaria());
                    }
                }

                if (existente == null) {

                    datos.setFechaAlta(LocalDate.now());
                    datos.setActivo(true);

                    pacientes.guardar(datos);
                    incorporados++;

                } else if (iguales(existente, datos)) {

                    sinCambios++;

                } else {

                    // Conservamos los datos internos del paciente.
                    datos.setId(existente.getId());
                    datos.setFechaAlta(existente.getFechaAlta());
                    datos.setActivo(existente.isActivo());
                    datos.setDni(existente.getDni());

                    pacientes.guardar(datos);

                    pacientes.registrarModificacion(
                            new RegistroModificacion(
                                    existente.getId(),
                                    usuario.nombre(),
                                    LocalDateTime.now()));

                    actualizados++;
                }
            }

            return new ResultadoSincronizacionAdmision(
                    incorporados, actualizados, sinCambios);
        }
    }

    private List<Paciente> validarLote(
            List<DatosPacienteAdmision> recibidos)
            throws AdmisionException {

        if (recibidos == null) {
            throw datosInvalidos();
        }

        List<Paciente> resultado = new ArrayList<>();
        Set<String> documentos = new HashSet<>();
        Set<String> tarjetas = new HashSet<>();

        for (DatosPacienteAdmision datos : recibidos) {

            Paciente paciente = convertir(datos);

            if (!PacientesServiceImpl.validar(paciente).isEmpty()) {
                throw datosInvalidos();
            }

            String dni = paciente.getDni()
                    .toUpperCase(Locale.ROOT);

            if (!documentos.add(dni)) {

                throw new AdmisionException(
                        502,
                        "La respuesta contiene pacientes duplicados");
            }

            String tarjeta = paciente.getNumeroTarjetaSanitaria();

            if (tarjeta != null) {

                if (!tarjetas.add(
                        tarjeta.toUpperCase(Locale.ROOT))) {

                    throw new AdmisionException(
                            502,
                            "La respuesta contiene tarjetas sanitarias duplicadas");
                }

                boolean tarjetaOcupada = pacientes
                        .buscarPorTarjeta(tarjeta)
                        .filter(p -> !p.getDni()
                                .equalsIgnoreCase(dni))
                        .isPresent();

                if (tarjetaOcupada) {

                    throw new AdmisionException(
                            409,
                            "La tarjeta sanitaria pertenece a otro paciente");
                }
            }

            resultado.add(paciente);
        }

        return resultado;
    }

    private Paciente convertir(DatosPacienteAdmision datos)
            throws AdmisionException {

        if (datos == null) {
            throw datosInvalidos();
        }

        Paciente paciente = new Paciente();

        paciente.setNombre(limpiar(datos.nombre()));
        paciente.setApellidos(limpiar(datos.apellidos()));
        paciente.setDni(limpiar(datos.dni()));
        paciente.setTelefono(limpiar(datos.telefono()));
        paciente.setEmail(limpiar(datos.email()));
        paciente.setDireccion(limpiar(datos.direccion()));
        paciente.setNumeroTarjetaSanitaria(
                limpiar(datos.numeroTarjetaSanitaria()));

        try {

            if (datos.fechaNacimiento() != null) {
                paciente.setFechaNacimiento(
                        LocalDate.parse(datos.fechaNacimiento()));
            }

        } catch (DateTimeParseException e) {

            throw datosInvalidos();
        }

        return paciente;
    }

    private static String limpiar(String texto) {

        return texto == null || texto.isBlank()
                ? null
                : texto.trim();
    }

    private static AdmisionException datosInvalidos() {

        return new AdmisionException(
                502,
                "El sistema de admisión ha devuelto datos de pacientes no válidos");
    }

    private static boolean iguales(Paciente a, Paciente b) {

        return Objects.equals(a.getNombre(), b.getNombre())
                && Objects.equals(a.getApellidos(), b.getApellidos())
                && Objects.equals(
                        a.getFechaNacimiento(),
                        b.getFechaNacimiento())
                && Objects.equals(a.getTelefono(), b.getTelefono())
                && Objects.equals(a.getEmail(), b.getEmail())
                && Objects.equals(a.getDireccion(), b.getDireccion())
                && Objects.equals(
                        a.getNumeroTarjetaSanitaria(),
                        b.getNumeroTarjetaSanitaria());
    }
}