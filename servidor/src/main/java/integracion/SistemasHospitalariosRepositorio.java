package integracion;

import java.util.List;
import java.util.Optional;

public interface SistemasHospitalariosRepositorio {

    SistemaHospitalario guardar(SistemaHospitalario sistema);

    Optional<SistemaHospitalario> buscarPorId(long id);

    List<SistemaHospitalario> todos();
}
