package rol;

import java.io.IOException;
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
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import paciente.Rol;
import paciente.ServicioNoDisponibleException;
import paciente.SinPermisoException;
import paciente.Usuario;

/** Comunicación HTTP con el servidor de CU38. */
public class RolesServiceHttp implements RolesService {

    private static final Gson GSON = new GsonBuilder()
            .registerTypeAdapter(LocalDateTime.class,
                    (JsonDeserializer<LocalDateTime>)
                            (json, tipo, contexto) -> {
                                try {
                                    return LocalDateTime.parse(
                                            json.getAsString());
                                } catch (RuntimeException e) {
                                    throw new JsonParseException(
                                            "Fecha no válida", e);
                                }
                            })
            .create();

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    private final String urlBase;

    public RolesServiceHttp(String urlBase) {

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
    public List<RolSistema> listar(Usuario usuario)
            throws SinPermisoException {

        String cuerpo = enviar(usuario, "/roles",
                "GET", null, 200);

        try {
            RolSistema[] roles = GSON.fromJson(
                    cuerpo, RolSistema[].class);

            if (roles == null) {
                throw new JsonParseException("Listado nulo");
            }

            for (RolSistema rol : roles) {
                comprobarRol(rol);
            }

            return List.of(roles);

        } catch (JsonParseException e) {
            throw new ServicioNoDisponibleException(
                    "El listado recibido no es válido", e);
        }
    }

    @Override
    public RolSistema consultar(Usuario usuario, long id)
            throws SinPermisoException {

        return leerRol(enviar(usuario, ruta(id),
                "GET", null, 200));
    }

    @Override
    public RolSistema crear(Usuario usuario, DatosRol datos)
            throws SinPermisoException {

        comprobarDatos(datos);

        return leerRol(enviar(usuario, "/roles",
                "POST", GSON.toJson(datos), 201));
    }

    @Override
    public RolSistema modificar(
            Usuario usuario, long id, DatosRol datos)
            throws SinPermisoException {

        comprobarDatos(datos);

        return leerRol(enviar(usuario, ruta(id),
                "PUT", GSON.toJson(datos), 200));
    }

    @Override
    public void desactivar(Usuario usuario, long id)
            throws SinPermisoException {

        enviar(usuario, ruta(id), "DELETE", null, 204);
    }

    private String enviar(Usuario usuario, String ruta,
            String metodo, String cuerpo, int esperado)
            throws SinPermisoException {

        if (usuario == null
                || usuario.nombre() == null
                || usuario.nombre().isBlank()
                || usuario.rol() != Rol.ADMINISTRADOR) {

            throw new SinPermisoException(
                    "Se requiere un Administrador del Sistema");
        }

        HttpRequest.Builder peticion = HttpRequest.newBuilder(
                URI.create(urlBase + ruta))
                .timeout(Duration.ofSeconds(10))
                .header("Accept", "application/json")
                .header("X-Usuario", usuario.nombre())
                .header("X-Rol", usuario.rol().name());

        if (cuerpo == null) {

            peticion.method(metodo,
                    HttpRequest.BodyPublishers.noBody());

        } else {

            peticion.header("Content-Type", "application/json");

            peticion.method(metodo,
                    HttpRequest.BodyPublishers.ofString(cuerpo));
        }

        try {
            HttpResponse<String> respuesta = http.send(
                    peticion.build(),
                    HttpResponse.BodyHandlers.ofString());

            comprobarRespuesta(respuesta, esperado);

            return respuesta.body();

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
            HttpResponse<String> respuesta, int esperado)
            throws SinPermisoException {

        int codigo = respuesta.statusCode();

        if (codigo == esperado) {
            return;
        }

        String mensaje = mensajeError(respuesta);

        switch (codigo) {

            case 400, 409:
                throw new IllegalArgumentException(mensaje);

            case 403:
                throw new SinPermisoException(mensaje);

            case 404:
                throw new NoSuchElementException(mensaje);

            default:
                throw new ServicioNoDisponibleException(mensaje);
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
            // Si no hay mensaje JSON, se utiliza el código HTTP.
        }

        return "Error HTTP " + respuesta.statusCode();
    }

    private static RolSistema leerRol(String cuerpo) {

        try {
            RolSistema rol = GSON.fromJson(
                    cuerpo, RolSistema.class);

            comprobarRol(rol);

            return rol;

        } catch (JsonParseException e) {

            throw new ServicioNoDisponibleException(
                    "El rol recibido no es válido", e);
        }
    }

    private static void comprobarRol(RolSistema rol) {

        if (rol == null
                || rol.id() <= 0
                || rol.nombre() == null
                || rol.nombre().isBlank()
                || rol.descripcion() == null
                || rol.modificadoPor() == null
                || rol.modificadoPor().isBlank()
                || rol.fechaModificacion() == null) {

            throw new JsonParseException(
                    "El rol recibido está incompleto");
        }
    }

    private static String ruta(long id) {

        if (id <= 0) {
            throw new IllegalArgumentException(
                    "El identificador no es válido");
        }

        return "/roles/" + id;
    }

    private static void comprobarDatos(DatosRol datos) {

        if (datos == null) {
            throw new IllegalArgumentException(
                    "Los datos son obligatorios");
        }
    }
}