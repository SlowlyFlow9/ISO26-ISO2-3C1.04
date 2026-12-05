package reporte;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import paciente.ServicioNoDisponibleException;
import paciente.SinPermisoException;
import paciente.Usuario;
import solicitud.Prioridad;

/** Comunicación HTTP con el servicio de tiempos de espera (D-063). */
public class TiemposEsperaServiceHttp
        implements TiemposEsperaService {

    private static final String RUTA =
            "/reportes/tiempos-espera";
    private static final Gson GSON = new Gson();

    private final String urlBase;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    public TiemposEsperaServiceHttp(String urlBase) {
        if (urlBase == null || urlBase.isBlank()) {
            throw new IllegalArgumentException(
                    "La dirección del servidor es obligatoria");
        }
        String direccion = urlBase.trim();
        this.urlBase = direccion.endsWith("/")
                ? direccion.substring(0, direccion.length() - 1)
                : direccion;
    }

    @Override
    public InformeTiemposEspera consultar(
            Usuario usuario,
            LocalDate desde,
            LocalDate hasta,
            Long tipoPruebaId,
            Prioridad prioridad)
            throws SinPermisoException {
        ValidadorTiemposEspera.comprobarPermiso(usuario);
        ValidadorTiemposEspera.validarPeriodo(desde, hasta);
        ValidadorTiemposEspera.validarTipoPruebaId(tipoPruebaId);

        StringBuilder ruta = new StringBuilder(RUTA)
                .append("?desde=").append(desde)
                .append("&hasta=").append(hasta);
        if (tipoPruebaId != null) {
            ruta.append("&tipoPruebaId=").append(tipoPruebaId);
        }
        if (prioridad != null) {
            ruta.append("&prioridad=").append(prioridad.name());
        }

        HttpRequest peticion = HttpRequest.newBuilder()
                .uri(URI.create(urlBase + ruta))
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json")
                .header("X-Usuario", usuario.nombre())
                .header("X-Rol", usuario.rol().name())
                .GET()
                .build();

        try {
            HttpResponse<String> respuesta = http.send(
                    peticion, HttpResponse.BodyHandlers.ofString());
            comprobarRespuesta(respuesta);
            return leerInforme(
                    respuesta.body(), desde, hasta,
                    tipoPruebaId, prioridad);
        } catch (IOException e) {
            throw new ServicioNoDisponibleException(
                    "No se pudo conectar con el servidor", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ServicioNoDisponibleException(
                    "La petición fue interrumpida", e);
        }
    }

    private static void comprobarRespuesta(
            HttpResponse<String> respuesta)
            throws SinPermisoException {
        if (respuesta.statusCode() == 200) {
            return;
        }
        String mensaje = mensajeError(respuesta);
        if (respuesta.statusCode() == 400) {
            throw new IllegalArgumentException(mensaje);
        }
        if (respuesta.statusCode() == 403) {
            throw new SinPermisoException(mensaje);
        }
        throw new ServicioNoDisponibleException(mensaje);
    }

    private static InformeTiemposEspera leerInforme(
            String cuerpo,
            LocalDate desde,
            LocalDate hasta,
            Long tipoPruebaId,
            Prioridad prioridad) {
        try {
            InformeTiemposEspera informe = GSON.fromJson(
                    cuerpo, InformeTiemposEspera.class);
            validarRespuesta(
                    informe, desde, hasta, tipoPruebaId, prioridad);
            return informe;
        } catch (RuntimeException e) {
            throw new ServicioNoDisponibleException(
                    "El informe de tiempos de espera recibido no es válido",
                    e);
        }
    }

    private static void validarRespuesta(
            InformeTiemposEspera informe,
            LocalDate desde,
            LocalDate hasta,
            Long tipoPruebaId,
            Prioridad prioridad) {
        if (informe == null
                || !desde.toString().equals(informe.desde())
                || !hasta.toString().equals(informe.hasta())
                || informe.grupos() == null) {
            throw new JsonParseException(
                    "El periodo o los grupos recibidos no son válidos");
        }

        Set<String> claves = new HashSet<>();
        long tipoAnterior = 0;
        Prioridad prioridadAnterior = null;
        for (InformeTiemposEspera.GrupoTiemposEspera grupo
                : informe.grupos()) {
            if (grupo == null
                    || grupo.tipoPruebaId() <= 0
                    || grupo.prioridad() == null
                    || grupo.solicitudesConCita() < 0
                    || grupo.solicitudesPendientes() < 0
                    || grupo.solicitudesConCita() == 0
                            && grupo.solicitudesPendientes() == 0
                    || tipoPruebaId != null
                            && grupo.tipoPruebaId() != tipoPruebaId
                    || prioridad != null
                            && grupo.prioridad() != prioridad
                    || !claves.add(
                            grupo.tipoPruebaId() + ":"
                                    + grupo.prioridad())) {
                throw new JsonParseException(
                        "El detalle del informe no es válido");
            }

            validarMedia(
                    grupo.solicitudesConCita(),
                    grupo.mediaDiasConCita());
            validarMedia(
                    grupo.solicitudesPendientes(),
                    grupo.mediaDiasPendientes());

            if (grupo.tipoPruebaId() < tipoAnterior
                    || grupo.tipoPruebaId() == tipoAnterior
                            && prioridadAnterior != null
                            && grupo.prioridad()
                                    .compareTo(prioridadAnterior) < 0) {
                throw new JsonParseException(
                        "El orden del informe no es válido");
            }
            tipoAnterior = grupo.tipoPruebaId();
            prioridadAnterior = grupo.prioridad();
        }
    }

    private static void validarMedia(long cantidad, Double media) {
        if (cantidad == 0) {
            if (media != null) {
                throw new JsonParseException(
                        "No debe haber media si no hay solicitudes");
            }
            return;
        }
        if (media == null || !Double.isFinite(media) || media < 0) {
            throw new JsonParseException(
                    "La media de espera recibida no es válida");
        }
    }

    private static String mensajeError(
            HttpResponse<String> respuesta) {
        try {
            var json = JsonParser.parseString(
                    respuesta.body()).getAsJsonObject();
            if (json.has("mensaje")
                    && !json.get("mensaje").isJsonNull()) {
                return json.get("mensaje").getAsString();
            }
        } catch (RuntimeException e) {
            return "Error HTTP " + respuesta.statusCode();
        }
        return "Error HTTP " + respuesta.statusCode();
    }
}
