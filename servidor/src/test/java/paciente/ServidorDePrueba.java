package paciente;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import com.sun.net.httpserver.HttpServer;

/** Servidor HTTP en un puerto libre para probar las rutas de D-077. */
public final class ServidorDePrueba implements AutoCloseable {

    public final HttpServer http;
    private final HttpClient cliente = HttpClient.newHttpClient();

    public ServidorDePrueba() throws IOException {
        http = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        http.start();
    }

    /** Petición con el rol dado (null: sin identidad). */
    public HttpResponse<String> pedir(String rol, String metodo, String ruta, String cuerpo)
            throws IOException, InterruptedException {
        var peticion = HttpRequest.newBuilder(
                        URI.create("http://127.0.0.1:" + http.getAddress().getPort() + ruta))
                .method(metodo, cuerpo == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(cuerpo));
        if (rol != null) {
            peticion.header("X-Usuario", "u").header("X-Rol", rol);
        }
        return cliente.send(peticion.build(), HttpResponse.BodyHandlers.ofString());
    }

    @Override
    public void close() {
        http.stop(0);
    }
}
