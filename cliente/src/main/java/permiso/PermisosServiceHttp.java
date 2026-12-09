package permiso;

import java.io.IOException;
import java.lang.reflect.Type;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSerializer;
import com.google.gson.reflect.TypeToken;

import paciente.ServicioNoDisponibleException;
import paciente.Usuario;

/**
 * CU39 - Cliente HTTP de la gestion de permisos. Usa JSON (D-022) y las rutas de D-066:
 * GET /permisos, GET y PUT /permisos/roles/{rolId} y GET /permisos/roles/{rolId}/historial.
 */
public class PermisosServiceHttp implements PermisosService {

    private static final Gson GSON = new GsonBuilder()
            .registerTypeAdapter(LocalDateTime.class,
                    (JsonSerializer<LocalDateTime>)
                    (fecha, tipo, contexto) -> new JsonPrimitive(fecha.toString()))
            .registerTypeAdapter(LocalDateTime.class,
                    (JsonDeserializer<LocalDateTime>)
                    (json, tipo, contexto) -> LocalDateTime.parse(json.getAsString()))
            .create();

    private static final String RUTA = "/permisos";

    private final HttpClient http;
    private final String urlBase;

    public PermisosServiceHttp(String urlBase) {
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
    public List<Permiso> consultarCatalogo(Usuario solicitante) {
        HttpResponse<String> respuesta = enviar(peticion(solicitante, RUTA).GET().build());
        comprobarRespuesta(respuesta);
        return leerLista(respuesta, new TypeToken<List<Permiso>>() { }.getType(),
                "El catálogo de permisos recibido no es válido");
    }

    @Override
    public List<String> consultarPermisosDeRol(Usuario solicitante, long rolId) {
        comprobarId(rolId);
        HttpResponse<String> respuesta = enviar(peticion(solicitante, rutaRol(rolId)).GET().build());
        comprobarRespuesta(respuesta);
        return leerLista(respuesta, new TypeToken<List<String>>() { }.getType(),
                "Los permisos del rol recibidos no son válidos");
    }

    @Override
    public List<String> asignarPermisos(Usuario solicitante, long rolId, DatosPermisos datos) {
        comprobarId(rolId);
        if (datos == null || datos.permisos() == null) {
            throw new IllegalArgumentException("Faltan los permisos que se asignan");
        }
        HttpResponse<String> respuesta = enviar(peticion(solicitante, rutaRol(rolId))
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(GSON.toJson(datos)))
                .build());
        comprobarRespuesta(respuesta);
        return leerLista(respuesta, new TypeToken<List<String>>() { }.getType(),
                "La respuesta de la asignación de permisos no es válida");
    }

    @Override
    public List<CambioPermisos> consultarHistorial(Usuario solicitante, long rolId) {
        comprobarId(rolId);
        HttpResponse<String> respuesta = enviar(
                peticion(solicitante, rutaRol(rolId) + "/historial").GET().build());
        comprobarRespuesta(respuesta);
        return leerLista(respuesta, new TypeToken<List<CambioPermisos>>() { }.getType(),
                "El historial de permisos recibido no es válido");
    }

    // ---- Utilidades ----

    private static String rutaRol(long rolId) {
        return RUTA + "/roles/" + rolId;
    }

    //El identificador del rol es positivo; si no, no se envia nada
    private static void comprobarId(long rolId) {
        if (rolId <= 0) {
            throw new IllegalArgumentException("El identificador del rol no es válido.");
        }
    }

    private HttpRequest.Builder peticion(Usuario solicitante, String ruta) {
        if (solicitante == null || solicitante.nombre() == null
                || solicitante.nombre().isBlank() || solicitante.rol() == null) {
            throw new IllegalArgumentException("El usuario no es válido");
        }
        return HttpRequest.newBuilder(URI.create(urlBase + ruta))
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json")
                .header("X-Usuario", solicitante.nombre())
                .header("X-Rol", solicitante.rol().name());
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

    private static <T> List<T> leerLista(HttpResponse<String> respuesta, Type tipo, String mensajeError) {
        try {
            List<T> lista = GSON.fromJson(respuesta.body(), tipo);
            if (lista == null || lista.contains(null)) {
                throw new IllegalStateException("Listado incompleto");
            }
            return List.copyOf(lista);
        } catch (RuntimeException e) {
            throw new ServicioNoDisponibleException(mensajeError, e);
        }
    }

    //Traduce los codigos de error de D-066 a excepciones con un mensaje para la pantalla
    private static void comprobarRespuesta(HttpResponse<String> respuesta) {
        int codigo = respuesta.statusCode();
        if (codigo == 200) {
            return;
        }
        switch (codigo) {
            case 400 -> throw new IllegalArgumentException(
                    "Los permisos indicados no son válidos o no hay cambios.");
            case 403 -> throw new SecurityException(
                    "No tienes permiso para gestionar permisos.");
            case 404 -> throw new NoSuchElementException(
                    "No se ha encontrado el rol.");
            case 409 -> throw new IllegalStateException(
                    "Los permisos de un rol básico o inactivo no se pueden modificar.");
            default -> throw new ServicioNoDisponibleException(
                    "No se pudo completar la operación. Error HTTP: " + codigo);
        }
    }
}
