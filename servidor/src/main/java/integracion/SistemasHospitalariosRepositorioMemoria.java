package integracion;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Repositorio en memoria conforme a D-024. */
public class SistemasHospitalariosRepositorioMemoria
        implements SistemasHospitalariosRepositorio {

    private final Map<Long, SistemaHospitalario> sistemas =
            new LinkedHashMap<>();

    private long siguienteId = 1;

    @Override
    public synchronized SistemaHospitalario guardar(
            SistemaHospitalario sistema) {
        if (sistema == null || sistema.id() < 0) {
            throw new IllegalArgumentException(
                    "El sistema hospitalario no es válido");
        }

        SistemaHospitalario guardado = sistema.id() == 0
                ? new SistemaHospitalario(
                        siguienteId++,
                        sistema.nombre(),
                        sistema.tipo(),
                        sistema.url(),
                        sistema.activo())
                : sistema;

        sistemas.put(guardado.id(), guardado);
        siguienteId = Math.max(siguienteId, guardado.id() + 1);
        return guardado;
    }

    @Override
    public synchronized Optional<SistemaHospitalario> buscarPorId(
            long id) {
        return Optional.ofNullable(sistemas.get(id));
    }

    @Override
    public synchronized List<SistemaHospitalario> todos() {
        return new ArrayList<>(sistemas.values());
    }
}
