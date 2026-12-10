package cita;

import java.util.List;
import java.util.Optional;

public interface CitasRepositorio {

    Cita guardar(Cita cita);

    Optional<Cita> buscarPorId(long id);

    List<Cita> listarPorPaciente(long pacienteId);

    // CU25: cita activa que ocupa un hueco.
    Optional<Cita> buscarActivaPorHueco(long huecoId);

    // CU30: todas las citas vinculadas al hueco.
    List<Cita> listarPorHueco(long huecoId);

    // CU31: citas vinculadas a una solicitud.
    List<Cita> listarPorSolicitud(long solicitudId);

    // CU32: consultar todas las citas existentes.
    List<Cita> todas();
}