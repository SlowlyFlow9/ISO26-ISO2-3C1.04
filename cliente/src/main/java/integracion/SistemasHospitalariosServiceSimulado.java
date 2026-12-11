package integracion;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

/** Permite probar la pantalla de CU42 sin conectar con el servidor. */
public class SistemasHospitalariosServiceSimulado
        implements SistemasHospitalariosService {

    private final List<SistemaHospitalario> sistemas =
            new ArrayList<>();

    private long siguienteId = 1;

    public SistemasHospitalariosServiceSimulado() {
        sistemas.add(new SistemaHospitalario(
                siguienteId++, "HIS de demostración", "HIS",
                "https://his.example.org", true));
        sistemas.add(new SistemaHospitalario(
                siguienteId++, "RIS de demostración", "RIS",
                "https://ris.example.org", true));
    }

    @Override
    public List<SistemaHospitalario> listar(Usuario usuario)
            throws SinPermisoException {
        comprobarPermiso(usuario);
        return List.copyOf(sistemas);
    }

    @Override
    public SistemaHospitalario crear(
            Usuario usuario,
            DatosSistemaHospitalario datos)
            throws SinPermisoException {
        comprobarPermiso(usuario);
        DatosSistemaHospitalario validos = validar(datos);
        SistemaHospitalario creado = new SistemaHospitalario(
                siguienteId++,
                validos.nombre(),
                validos.tipo(),
                validos.url(),
                true);
        sistemas.add(creado);
        return creado;
    }

    @Override
    public SistemaHospitalario modificar(
            Usuario usuario,
            long id,
            DatosSistemaHospitalario datos)
            throws SinPermisoException {
        comprobarPermiso(usuario);
        SistemaHospitalario actual = buscar(id);
        DatosSistemaHospitalario validos = validar(datos);
        SistemaHospitalario modificado = new SistemaHospitalario(
                actual.id(),
                validos.nombre(),
                validos.tipo(),
                validos.url(),
                validos.activo());
        sistemas.set(sistemas.indexOf(actual), modificado);
        return modificado;
    }

    private SistemaHospitalario buscar(long id) {
        return sistemas.stream()
                .filter(sistema -> sistema.id() == id)
                .findFirst()
                .orElseThrow(() -> new NoSuchElementException(
                        "No existe el sistema hospitalario con id " + id));
    }

    private static DatosSistemaHospitalario validar(
            DatosSistemaHospitalario datos) {
        if (datos == null) {
            throw new IllegalArgumentException(
                    "Los datos son obligatorios");
        }
        return ValidadorSistemaHospitalario.validar(
                datos.nombre(), datos.tipo(), datos.url(), datos.activo());
    }

    private static void comprobarPermiso(Usuario usuario)
            throws SinPermisoException {
        if (usuario == null
                || usuario.nombre() == null
                || usuario.nombre().isBlank()
                || usuario.rol() != Rol.ADMINISTRADOR) {
            throw new SinPermisoException(
                    "Solo el administrador puede gestionar el catálogo");
        }
    }
}
