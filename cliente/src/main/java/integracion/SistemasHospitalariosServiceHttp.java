package integracion;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.NoSuchElementException;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

import paciente.Rol;
import paciente.ServicioNoDisponibleException;
import paciente.SinPermisoException;
import paciente.Usuario;

/** Comunicación HTTP con el servicio de CU42. */
public class SistemasHospitalariosServiceHttp
        implements SistemasHospitalariosService {

    private static final Gson GSON = new Gson();
    private static final String RUTA = "/sistemas-hospitalarios";

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    private final String urlBase;

    public SistemasHospitalariosServiceHttp(String urlBase) {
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
    public List<SistemaHospitalario> listar(Usuario usuario)
            throws SinPermisoException {
        String cuerpo = enviar(usuario, RUTA, "GET", null, 200);
        try {
            SistemaHospitalario[] sistemas = GSON.fromJson(
                    cuerpo, SistemaHospitalario[].class);
            if (sistemas == null) {
                throw new JsonParseException("Listado nulo");
            }
            for (SistemaHospitalario sistema : sistemas) {
                comprobarSistema(sistema);
            }
            return List.of(sistemas);
        } catch (JsonParseException | NullPointerException e) {
            throw new ServicioNoDisponibleException(
                    "El listado de sistemas recibido no es válido", e);
        }
    }

    @Override
    public SistemaHospitalario crear(
            Usuario usuario,
            DatosSistemaHospitalario datos)
            throws SinPermisoException {
        DatosSistemaHospitalario validos = comprobarDatos(datos);
        return leerSistema(enviar(
                usuario, RUTA, "POST", GSON.toJson(validos), 201));
    }

    @Override
    public SistemaHospitalario modificar(
            Usuario usuario,
            long id,
            DatosSistemaHospitalario datos)
            throws SinPermisoException {
        String ruta = ruta(id);
        DatosSistemaHospitalario validos = comprobarDatos(datos);
        return leerSistema(enviar(
                usuario, ruta, "PUT", GSON.toJson(validos), 200));
    }

    private String enviar(
            Usuario usuario,
            String ruta,
            String metodo,
            String cuerpo,
            int esperado)
            throws SinPermisoException {
        comprobarPermiso(usuario);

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
            peticion.header("Content-Type", "application/json")
                    .method(metodo,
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

    private static void comprobarRespuesta(
            HttpResponse<String> respuesta,
            int esperado)
            throws SinPermisoException {
        int codigo = respuesta.statusCode();
        if (codigo == esperado) {
            return;
        }

        String mensaje = mensajeError(respuesta);
        switch (codigo) {
            case 400, 409 -> throw new IllegalArgumentException(mensaje);
            case 403 -> throw new SinPermisoException(mensaje);
            case 404 -> throw new NoSuchElementException(mensaje);
            default -> throw new ServicioNoDisponibleException(mensaje);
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
            // La respuesta de error puede no incluir un mensaje JSON.
        }
        return "Error HTTP " + respuesta.statusCode();
    }

    private static SistemaHospitalario leerSistema(String cuerpo) {
        try {
            SistemaHospitalario sistema = GSON.fromJson(
                    cuerpo, SistemaHospitalario.class);
            comprobarSistema(sistema);
            return sistema;
        } catch (JsonParseException | NullPointerException e) {
            throw new ServicioNoDisponibleException(
                    "La configuración recibida no es válida", e);
        }
    }

    private static void comprobarSistema(SistemaHospitalario sistema) {
        if (sistema == null
                || sistema.id() <= 0
                || sistema.nombre() == null
                || sistema.nombre().isBlank()
                || sistema.tipo() == null
                || sistema.tipo().isBlank()
                || sistema.url() == null
                || sistema.url().isBlank()) {
            throw new JsonParseException(
                    "La configuración recibida está incompleta");
        }
    }

    private static DatosSistemaHospitalario comprobarDatos(
            DatosSistemaHospitalario datos) {
        if (datos == null) {
            throw new IllegalArgumentException(
                    "Los datos son obligatorios");
        }
        return ValidadorSistemaHospitalario.validar(
                datos.nombre(), datos.tipo(), datos.url(), datos.activo());
    }

    private static String ruta(long id) {
        if (id <= 0) {
            throw new IllegalArgumentException(
                    "El identificador no es válido");
        }
        return RUTA + "/" + id;
    }
}
