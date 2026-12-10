package integracion;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import imagen.DatosCreacionImagen;
import imagen.DatosImagenInvalidosException;
import imagen.ImagenPrueba;
import imagen.ImagenesRepositorio;
import imagen.ValidadorImagen;

import paciente.ControlAcceso;
import paciente.Rol;
import paciente.SinPermisoException;
import paciente.Usuario;

import solicitud.SolicitudPrueba;
import solicitud.SolicitudesRepositorio;

/** Servicio de intercambio de estudios e imágenes (CU48). */
public class IntercambioRisService {

    private final SistemasHospitalariosRepositorio sistemas;
    private final SolicitudesRepositorio solicitudes;
    private final ImagenesRepositorio imagenes;
    private final RisClienteHttp clienteRis;

    public record Resultado(
            long sistemaId,
            long solicitudId,
            int imagenes,
            String operacion) {
    }

    public IntercambioRisService(
            SistemasHospitalariosRepositorio sistemas,
            SolicitudesRepositorio solicitudes,
            ImagenesRepositorio imagenes,
            RisClienteHttp clienteRis) {

        this.sistemas = sistemas;
        this.solicitudes = solicitudes;
        this.imagenes = imagenes;
        this.clienteRis = clienteRis;
    }

    public Resultado enviar(Usuario usuario,
            long sistemaId, long solicitudId)
            throws SinPermisoException, RisException {

        ControlAcceso.exigir(usuario, Rol.ADMINISTRADOR);

        SistemaHospitalario sistema = buscarSistema(sistemaId);
        SolicitudPrueba solicitud = buscarSolicitud(solicitudId);

        List<DatosCreacionImagen> datos = imagenes
                .listarPorSolicitud(solicitudId)
                .stream()
                .map(imagen -> new DatosCreacionImagen(
                        solicitudId,
                        imagen.nombre(),
                        imagen.tipoContenido(),
                        imagen.contenido()))
                .toList();

        EstudioRis estudio = new EstudioRis(
                solicitudId,
                solicitud.getPacienteId(),
                solicitud.getTipoPruebaId(),
                datos);

        validarEstudio(estudio, solicitud, 400);

        clienteRis.enviar(sistema, estudio);

        return new Resultado(sistemaId, solicitudId,
                datos.size(), "ENVIO");
    }

    public synchronized Resultado recibir(Usuario usuario,
            long sistemaId, long solicitudId)
            throws SinPermisoException, RisException {

        ControlAcceso.exigir(usuario, Rol.ADMINISTRADOR);

        SistemaHospitalario sistema = buscarSistema(sistemaId);
        SolicitudPrueba solicitud = buscarSolicitud(solicitudId);

        EstudioRis estudio = clienteRis.recibir(sistema, solicitudId);

        // Se valida el estudio completo antes de guardar imágenes.
        validarEstudio(estudio, solicitud, 502);

        List<ImagenPrueba> existentes = new ArrayList<>(
                imagenes.listarPorSolicitud(solicitudId));

        int importadas = 0;

        for (DatosCreacionImagen datos : estudio.imagenes()) {

            boolean duplicada = existentes.stream().anyMatch(imagen ->
                    imagen.nombre().equals(datos.nombre().trim())
                    && imagen.tipoContenido().equals(datos.tipoContenido())
                    && imagen.contenido().equals(datos.contenido()));

            if (!duplicada) {
                ImagenPrueba nueva = imagenes.guardar(
                        new ImagenPrueba(
                                0,
                                solicitudId,
                                datos.nombre().trim(),
                                datos.tipoContenido(),
                                datos.contenido(),
                                solicitud.getMedicoId(),
                                LocalDateTime.now()));

                existentes.add(nueva);
                importadas++;
            }
        }

        return new Resultado(sistemaId, solicitudId,
                importadas, "RECEPCION");
    }

    private SistemaHospitalario buscarSistema(long id)
            throws RisException {

        if (id <= 0) {
            throw new RisException(400, "Identificador de RIS incorrecto");
        }

        SistemaHospitalario sistema = sistemas.buscarPorId(id)
                .orElseThrow(() -> new RisException(404,
                        "No existe el sistema hospitalario"));

        if (!"RIS".equalsIgnoreCase(sistema.tipo()) || !sistema.activo()) {
            throw new RisException(400,
                    "El sistema debe ser de tipo RIS y estar activo");
        }

        return sistema;
    }

    private SolicitudPrueba buscarSolicitud(long id)
            throws RisException {

        if (id <= 0) {
            throw new RisException(400,
                    "Identificador de solicitud incorrecto");
        }

        return solicitudes.buscarPorId(id)
                .orElseThrow(() -> new RisException(404,
                        "No existe la solicitud"));
    }

    private void validarEstudio(EstudioRis estudio,
            SolicitudPrueba solicitud, int estado)
            throws RisException {

        if (estudio == null
                || estudio.solicitudId() != solicitud.getId()
                || estudio.pacienteId() != solicitud.getPacienteId()
                || estudio.tipoPruebaId() != solicitud.getTipoPruebaId()
                || estudio.imagenes() == null) {

            throw new RisException(estado,
                    "El estudio no coincide con la solicitud");
        }

        for (DatosCreacionImagen datos : estudio.imagenes()) {

            if (datos == null
                    || datos.solicitudId() != solicitud.getId()) {
                throw new RisException(estado,
                        "Imagen asociada a una solicitud incorrecta");
            }

            try {
                ValidadorImagen.validar(datos);
            } catch (DatosImagenInvalidosException e) {
                throw new RisException(estado,
                        "El estudio contiene una imagen no válida");
            }
        }
    }
}
