package paciente;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import com.sun.net.httpserver.HttpServer;

/** Servidor que responde siempre lo último que se le ha indicado y anota la petición recibida. */
public final class ServidorFalso implements AutoCloseable {

    private final HttpServer http;
    private int estado = 200;
    private String cuerpo = "{}";
    public String recibido;

    public ServidorFalso() throws IOException {
        http = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        http.createContext("/", exchange -> {
            recibido = exchange.getRequestMethod() + " " + exchange.getRequestURI();
            byte[] bytes = cuerpo.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(estado, bytes.length);
            try (var salida = exchange.getResponseBody()) {
                salida.write(bytes);
            }
        });
        http.start();
    }

    public void responder(int nuevoEstado, String nuevoCuerpo) {
        estado = nuevoEstado;
        cuerpo = nuevoCuerpo;
    }

    public void error(int nuevoEstado, String codigo) {
        responder(nuevoEstado, "{\"error\":\"" + codigo + "\",\"mensaje\":\"m\"}");
    }

    public String url() {
        return "http://127.0.0.1:" + http.getAddress().getPort() + "/";
    }

    @Override
    public void close() {
        http.stop(0);
    }
}
