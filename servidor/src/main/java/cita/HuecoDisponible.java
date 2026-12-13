package cita;

import java.time.LocalDate;
import java.time.LocalTime;

/** CU25: hueco libre en el que se puede dar una cita. */
public record HuecoDisponible(
        long id,
        LocalDate fecha,
        LocalTime horaInicio,
        LocalTime horaFin,
        long medicoId) {
}
