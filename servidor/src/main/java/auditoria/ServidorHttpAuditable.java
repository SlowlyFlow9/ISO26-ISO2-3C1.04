package auditoria;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.Set;
import java.util.concurrent.Executor;

import com.sun.net.httpserver.HttpContext;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

public final class ServidorHttpAuditable extends HttpServer {

    private static final Set<String> RUTAS_CLINICAS = Set.of(
            "/pacientes",
            "/solicitudes",
            "/listas-espera",
            "/citas",
            "/informes",
            "/imagenes",
            "/historial-pruebas",
            "/incidencias-pacientes",
            "/encuestas",
            "/seguimientos",
            "/notificaciones",
            "/prioridades",
            "/estadisticas/solicitudes",
            "/reportes/tiempos-espera");

    private final HttpServer servidor;
    private final AuditoriaAccesosService auditoria;
    // CU40: auditoría de las actividades de los usuarios (D-067); puede ser null.
    private final AuditoriaActividadesService actividades;

    public ServidorHttpAuditable(
            HttpServer servidor,
            AuditoriaAccesosService auditoria) {
        this(servidor, auditoria, null);
    }

    // CU40: añade además el registro de las actividades que modifican datos.
    // Hace falta al menos una de las dos auditorías.
    public ServidorHttpAuditable(
            HttpServer servidor,
            AuditoriaAccesosService auditoria,
            AuditoriaActividadesService actividades) {
        if (servidor == null || auditoria == null && actividades == null) {
            throw new IllegalArgumentException(
                    "El servidor y la auditoría son obligatorios");
        }
        this.servidor = servidor;
        this.auditoria = auditoria;
        this.actividades = actividades;
    }

    @Override
    public void bind(
            InetSocketAddress direccion,
            int backlog) throws IOException {
        servidor.bind(direccion, backlog);
    }

    @Override
    public void start() {
        servidor.start();
    }

    @Override
    public void setExecutor(Executor executor) {
        servidor.setExecutor(executor);
    }

    @Override
    public Executor getExecutor() {
        return servidor.getExecutor();
    }

    @Override
    public void stop(int retraso) {
        servidor.stop(retraso);
    }

    @Override
    public HttpContext createContext(
            String ruta,
            HttpHandler manejador) {
        HttpContext contexto =
                servidor.createContext(ruta, manejador);
        agregarFiltro(contexto);
        return contexto;
    }

    @Override
    public HttpContext createContext(String ruta) {
        HttpContext contexto = servidor.createContext(ruta);
        agregarFiltro(contexto);
        return contexto;
    }

    @Override
    public void removeContext(String ruta) {
        servidor.removeContext(ruta);
    }

    @Override
    public void removeContext(HttpContext contexto) {
        servidor.removeContext(contexto);
    }

    @Override
    public InetSocketAddress getAddress() {
        return servidor.getAddress();
    }

    private void agregarFiltro(HttpContext contexto) {
        if (auditoria != null && RUTAS_CLINICAS.contains(contexto.getPath())) {
            contexto.getFilters().add(
                    new FiltroAuditoriaAccesos(auditoria));
        }
        // CU40: las modificaciones se registran en todas las rutas (D-067).
        if (actividades != null) {
            contexto.getFilters().add(
                    new FiltroAuditoriaActividades(actividades));
        }
    }
}
