package auditoria;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonDeserializer;
import com.google.gson.reflect.TypeToken;

import paciente.ServicioNoDisponibleException;
import paciente.Usuario;

/**
 * CU40 - Cliente HTTP de la auditoria de actividades. Usa JSON (D-022) y la ruta de D-067:
 * GET /auditoria/actividades?usuario=&recurso=&desde=&hasta= (fechas en formato ISO).
 */
public class AuditoriaActividadesServiceHttp implements AuditoriaActividadesService {

    private static final Gson GSON = new GsonBuilder()
            .registerTypeAdapter(LocalDateTime.class,
                    (JsonDeserializer<LocalDateTime>)
                    (json, tipo, contexto) -> LocalDateTime.parse(json.getAsString()))
            .create();

    private static final String RUTA = "/auditoria/actividades";

    private final HttpClient http;
    private final String urlBase;

    public AuditoriaActividadesServiceHttp(String urlBase) {
        if (urlBase == null || urlBase.isBlank()) {
            throw new IllegalArgumentException("La dirección del servidor es obligatoria");
        }
        String direccion = urlBase.trim();
        this.urlBase = direccion.endsWith("/")
                ? direccion.substring(0, direccion.length() - 1)
                : direccion;
        this.http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    @Override
    public List<ActividadUsuario> consultar(Usuario solicitante, FiltroActividades filtro) {
        if (solicitante == null || solicitante.nombre() == null
                || solicitante.nombre().isBlank() || solicitante.rol() == null) {
            throw new IllegalArgumentException("El usuario no es válido");
        }
        HttpRequest peticion = HttpRequest.newBuilder(URI.create(urlBase + RUTA + consulta(filtro)))
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json")
                .header("X-Usuario", solicitante.nombre())
                .header("X-Rol", solicitante.rol().name())
                .GET()
                .build();

        HttpResponse<String> respuesta = enviar(peticion);
        comprobarRespuesta(respuesta);
        try {
            List<ActividadUsuario> lista = GSON.fromJson(respuesta.body(),
                    new TypeToken<List<ActividadUsuario>>() { }.getType());
            if (lista == null || lista.contains(null)) {
                throw new IllegalStateException("Listado incompleto");
            }
            return List.copyOf(lista);
        } catch (RuntimeException e) {
            throw new ServicioNoDisponibleException("El registro de actividades recibido no es válido", e);
        }
    }

    //Parametros de la consulta; solo se envian los filtros que tienen valor
    static String consulta(FiltroActividades filtro) {
        if (filtro == null) {
            return "";
        }
        List<String> parametros = new ArrayList<>();
        anadir(parametros, "usuario", filtro.usuario());
        anadir(parametros, "recurso", filtro.recurso());
        anadir(parametros, "desde", filtro.desde() == null ? null : filtro.desde().toString());
        anadir(parametros, "hasta", filtro.hasta() == null ? null : filtro.hasta().toString());
        return parametros.isEmpty() ? "" : "?" + String.join("&", parametros);
    }

    private static void anadir(List<String> parametros, String nombre, String valor) {
        if (valor != null && !valor.isBlank()) {
            parametros.add(nombre + "=" + URLEncoder.encode(valor.trim(), StandardCharsets.UTF_8));
        }
    }

    private HttpResponse<String> enviar(HttpRequest peticion) {
        try {
            return http.send(peticion, HttpResponse.BodyHandlers.ofString());
        } catch (IOException e) {
            throw new ServicioNoDisponibleException("No se pudo conectar con el servidor", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ServicioNoDisponibleException("La petición fue interrumpida", e);
        }
    }

    //Traduce los codigos de error de D-067 a excepciones con un mensaje para la pantalla
    private static void comprobarRespuesta(HttpResponse<String> respuesta) {
        int codigo = respuesta.statusCode();
        if (codigo == 200) {
            return;
        }
        switch (codigo) {
            case 400 -> throw new IllegalArgumentException(
                    "Los filtros de la consulta no son válidos.");
            case 403 -> throw new SecurityException(
                    "No tienes permiso para consultar la auditoría de actividades.");
            default -> throw new ServicioNoDisponibleException(
                    "No se pudo completar la operación. Error HTTP: " + codigo);
        }
    }
}
