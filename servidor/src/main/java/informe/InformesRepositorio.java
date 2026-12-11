package informe;

import java.util.List;
import java.util.Optional;

/**
 * CU15 y CU16 - Almacenamiento de los informes de pruebas (D-049).
 */
public interface InformesRepositorio {

    //Guarda un informe; si su id es 0 se le asigna uno nuevo
    InformePrueba guardar(InformePrueba informe);

    //Busca un informe por su identificador
    Optional<InformePrueba> buscarPorId(long id);

    //Busca el informe de una solicitud (cada solicitud tiene como maximo uno)
    Optional<InformePrueba> buscarPorSolicitud(long solicitudId);

    //CU16: informes de un paciente, del mas reciente al mas antiguo
    List<InformePrueba> listarPorPaciente(long pacienteId);
}
