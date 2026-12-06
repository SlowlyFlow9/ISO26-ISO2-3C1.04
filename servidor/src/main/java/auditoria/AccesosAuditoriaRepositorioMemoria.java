package auditoria;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class AccesosAuditoriaRepositorioMemoria
        implements AccesosAuditoriaRepositorio {

    private final List<AccesoClinico> accesos = new ArrayList<>();
    private long siguienteId = 1;

    @Override
    public synchronized AccesoClinico guardar(
            AccesoClinico acceso) {
        if (acceso == null) {
            throw new IllegalArgumentException(
                    "El acceso auditado es obligatorio");
        }
        AccesoClinico guardado = new AccesoClinico(
                siguienteId++,
                acceso.usuario(),
                acceso.rol(),
                acceso.fechaHora(),
                acceso.operacion(),
                acceso.recurso(),
                acceso.recursoId(),
                acceso.resultado());
        accesos.add(guardado);
        return guardado;
    }

    @Override
    public synchronized List<AccesoClinico> listar() {
        return accesos.stream()
                .sorted(Comparator
                        .comparing(AccesoClinico::fechaHora)
                        .reversed()
                        .thenComparing(
                                Comparator.comparingLong(
                                        AccesoClinico::id)
                                        .reversed()))
                .toList();
    }
}
