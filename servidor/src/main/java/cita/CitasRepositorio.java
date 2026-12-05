package cita;

import java.util.List;
import java.util.Optional;

public interface CitasRepositorio {

    Cita guardar(Cita cita);

    Optional<Cita> buscarPorId(long id);

    List<Cita> listarPorPaciente(long pacienteId);

    // CU25: la cita PROGRAMADA o CONFIRMADA que ocupa un hueco, si la hay
    Optional<Cita> buscarActivaPorHueco(long huecoId);

    // CU30: todas las citas vinculadas al hueco, incluidas las históricas.
    List<Cita> listarPorHueco(long huecoId);

    // CU31: citas vinculadas a una solicitud, incluidas las canceladas.
    List<Cita> listarPorSolicitud(long solicitudId);
}