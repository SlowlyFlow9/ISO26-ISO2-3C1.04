package integracion;

import java.util.Comparator;
import java.util.List;

import informe.InformePrueba;
import informe.InformesRepositorio;
import paciente.ControlAcceso;
import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

/** Reglas de negocio del intercambio de informes con la HCE (CU46). */
public class IntercambioHceService {

    private final SistemasHospitalariosRepositorio sistemas;
    private final InformesRepositorio informes;
    private final HceClienteHttp clienteHce;

    public record Resultado(long informeId, long pacienteId, String operacion) {
    }

    public IntercambioHceService(
            SistemasHospitalariosRepositorio sistemas,
            InformesRepositorio informes,
            HceClienteHttp clienteHce) {
        if (sistemas == null || informes == null || clienteHce == null) {
            throw new IllegalArgumentException(
                    "Los repositorios y el cliente HCE son obligatorios");
        }
        this.sistemas = sistemas;
        this.informes = informes;
        this.clienteHce = clienteHce;
    }

    public Resultado enviar(Usuario usuario, long informeId)
            throws SinPermisoException, HceException {

        ControlAcceso.exigir(usuario, Rol.ADMINISTRADOR);
        comprobarId(informeId, "El identificador del informe no es válido");

        InformePrueba informe = informes.buscarPorId(informeId)
                .orElseThrow(() ->
                        new HceException(404, "No existe el informe"));

        clienteHce.enviar(hceActiva(), informe);
        return new Resultado(informe.id(), informe.pacienteId(), "ENVIO");
    }

    public List<InformePrueba> consultarInformes(
            Usuario usuario, long pacienteId)
            throws SinPermisoException, HceException {

        ControlAcceso.exigir(usuario, Rol.ADMINISTRADOR);
        comprobarId(pacienteId,
                "El identificador del paciente no es válido");

        List<InformePrueba> resultado =
                clienteHce.consultar(hceActiva(), pacienteId);

        for (InformePrueba informe : resultado) {
            if (informe == null
                    || informe.id() <= 0
                    || informe.solicitudId() <= 0
                    || informe.pacienteId() != pacienteId
                    || informe.tipoPruebaId() <= 0
                    || informe.hallazgos() == null
                    || informe.hallazgos().isBlank()
                    || informe.conclusion() == null
                    || informe.conclusion().isBlank()
                    || informe.realizadoPor() == null
                    || informe.realizadoPor().isBlank()
                    || informe.fechaCreacion() == null) {
                throw new HceException(502,
                        "La HCE ha devuelto un informe no válido");
            }
        }

        return List.copyOf(resultado);
    }

    private SistemaHospitalario hceActiva() throws HceException {
        return sistemas.todos().stream()
                .filter(SistemaHospitalario::activo)
                .filter(sistema ->
                        "HCE".equalsIgnoreCase(sistema.tipo()))
                .min(Comparator.comparingLong(SistemaHospitalario::id))
                .orElseThrow(() -> new HceException(503,
                        "No hay ninguna HCE activa configurada"));
    }

    private static void comprobarId(long id, String mensaje)
            throws HceException {
        if (id <= 0) {
            throw new HceException(400, mensaje);
        }
    }
}
