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

/** Comunicación HTTP con el servicio de ocupación de agendas (D-062). */
public class OcupacionAgendasServiceHttp
        implements OcupacionAgendasService {

    private static final String RUTA =
            "/reportes/ocupacion-agendas";
    private static final Gson GSON = new Gson();

    private final String urlBase;
    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    public OcupacionAgendasServiceHttp(String urlBase) {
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
    public InformeOcupacionAgendas consultar(
            Usuario usuario,
            LocalDate desde,
            LocalDate hasta,
            Long medicoId,
            Long agendaId)
            throws SinPermisoException {
        ValidadorOcupacionAgendas.comprobarPermiso(usuario);
        ValidadorOcupacionAgendas.validarPeriodo(desde, hasta);
        ValidadorOcupacionAgendas.validarFiltros(medicoId, agendaId);

        StringBuilder ruta = new StringBuilder(RUTA)
                .append("?desde=").append(desde)
                .append("&hasta=").append(hasta);
        if (medicoId != null) {
            ruta.append("&medicoId=").append(medicoId);
        }
        if (agendaId != null) {
            ruta.append("&agendaId=").append(agendaId);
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
                    respuesta.body(), desde, hasta, medicoId, agendaId);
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

    private static InformeOcupacionAgendas leerInforme(
            String cuerpo,
            LocalDate desde,
            LocalDate hasta,
            Long medicoId,
            Long agendaId) {
        try {
            InformeOcupacionAgendas informe = GSON.fromJson(
                    cuerpo, InformeOcupacionAgendas.class);
            validarRespuesta(
                    informe, desde, hasta, medicoId, agendaId);
            return informe;
        } catch (RuntimeException e) {
            throw new ServicioNoDisponibleException(
                    "El informe de ocupación recibido no es válido", e);
        }
    }

    private static void validarRespuesta(
            InformeOcupacionAgendas informe,
            LocalDate desde,
            LocalDate hasta,
            Long medicoId,
            Long agendaId) {
        if (informe == null
                || !desde.toString().equals(informe.desde())
                || !hasta.toString().equals(informe.hasta())) {
            throw new JsonParseException(
                    "El periodo recibido no es válido");
        }

        Set<Long> agendasUnicas = new HashSet<>();
        LocalDate fechaAnterior = null;
        long idAnterior = 0;
        for (InformeOcupacionAgendas.OcupacionAgenda fila
                : informe.agendas()) {
            LocalDate fecha = LocalDate.parse(fila.fecha());
            if (fila.agendaId() <= 0
                    || fila.medicoId() <= 0
                    || !agendasUnicas.add(fila.agendaId())
                    || fecha.isBefore(desde)
                    || fecha.isAfter(hasta)
                    || fila.huecosOcupados() < 0
                    || fila.capacidad() < 0
                    || fila.huecosOcupados() > fila.capacidad()
                    || medicoId != null
                            && fila.medicoId() != medicoId
                    || agendaId != null
                            && fila.agendaId() != agendaId) {
                throw new JsonParseException(
                        "El detalle del informe no es válido");
            }

            validarPorcentaje(fila);

            if (fechaAnterior != null
                    && (fecha.isBefore(fechaAnterior)
                    || fecha.equals(fechaAnterior)
                            && fila.agendaId() < idAnterior)) {
                throw new JsonParseException(
                        "El orden del informe no es válido");
            }
            fechaAnterior = fecha;
            idAnterior = fila.agendaId();
        }
    }

    private static void validarPorcentaje(
            InformeOcupacionAgendas.OcupacionAgenda fila) {
        Double porcentaje = fila.porcentajeOcupacion();
        if (fila.capacidad() == 0) {
            if (porcentaje != null) {
                throw new JsonParseException(
                        "Una agenda sin capacidad no puede tener porcentaje");
            }
            return;
        }
        double esperado =
                100.0 * fila.huecosOcupados() / fila.capacidad();
        if (porcentaje == null
                || porcentaje < 0
                || porcentaje > 100
                || Math.abs(porcentaje - esperado) > 0.0001) {
            throw new JsonParseException(
                    "El porcentaje de ocupación no es válido");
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
