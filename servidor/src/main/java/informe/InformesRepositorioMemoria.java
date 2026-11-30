package informe;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * CU15 y CU16 - Informes de pruebas en memoria (D-024).
 */
public class InformesRepositorioMemoria implements InformesRepositorio {

    //Del mas reciente al mas antiguo; a igual fecha, el de mayor id primero
    private static final Comparator<InformePrueba> MAS_RECIENTE_PRIMERO =
            Comparator.comparing(InformePrueba::fechaCreacion,
                            Comparator.nullsFirst(Comparator.<LocalDateTime>naturalOrder()))
                    .thenComparingLong(InformePrueba::id)
                    .reversed();

    private final Map<Long, InformePrueba> informes = new LinkedHashMap<>();
    private long siguienteId = 1;

    @Override
    public synchronized InformePrueba guardar(InformePrueba informe) {
        if (informe == null) {
            throw new IllegalArgumentException("El informe no puede ser nulo");
        }
        if (informe.id() < 0) {
            throw new IllegalArgumentException("El identificador no puede ser negativo");
        }
        InformePrueba guardado = informe.id() == 0 ? informe.conId(siguienteId++) : informe;
        siguienteId = Math.max(siguienteId, guardado.id() + 1);
        informes.put(guardado.id(), guardado);
        return guardado;
    }

    @Override
    public synchronized Optional<InformePrueba> buscarPorId(long id) {
        return Optional.ofNullable(informes.get(id));
    }

    @Override
    public synchronized Optional<InformePrueba> buscarPorSolicitud(long solicitudId) {
        return informes.values().stream()
                .filter(i -> i.solicitudId() == solicitudId)
                .findFirst();
    }

    @Override
    public synchronized List<InformePrueba> listarPorPaciente(long pacienteId) {
        List<InformePrueba> resultado = new ArrayList<>();
        for (InformePrueba informe : informes.values()) {
            if (informe.pacienteId() == pacienteId) resultado.add(informe);
        }
        resultado.sort(MAS_RECIENTE_PRIMERO);
        return resultado;
    }
}
