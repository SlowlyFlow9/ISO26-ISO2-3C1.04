package reporte;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

import paciente.SinPermisoException;
import paciente.Usuario;
import solicitud.Prioridad;

/** Servicio simulado de informes de tiempos de espera. */
public class TiemposEsperaServiceSimulado
        implements TiemposEsperaService {

    private final List<InformeTiemposEspera.GrupoTiemposEspera> grupos;

    public TiemposEsperaServiceSimulado() {
        this(List.of(
                new InformeTiemposEspera.GrupoTiemposEspera(
                        1, Prioridad.URGENTE, 8, 1.75, 2, 0.5),
                new InformeTiemposEspera.GrupoTiemposEspera(
                        2, Prioridad.ORDINARIA, 12, 4.25, 5, 2.0)));
    }

    public TiemposEsperaServiceSimulado(
            List<InformeTiemposEspera.GrupoTiemposEspera> grupos) {
        this.grupos = List.copyOf(grupos);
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

        Stream<InformeTiemposEspera.GrupoTiemposEspera> resultado =
                grupos.stream();
        if (tipoPruebaId != null) {
            resultado = resultado.filter(grupo ->
                    grupo.tipoPruebaId() == tipoPruebaId);
        }
        if (prioridad != null) {
            resultado = resultado.filter(grupo ->
                    grupo.prioridad() == prioridad);
        }

        List<InformeTiemposEspera.GrupoTiemposEspera> filtrados =
                resultado.toList();
        return new InformeTiemposEspera(
                desde.toString(), hasta.toString(), filtrados);
    }
}
