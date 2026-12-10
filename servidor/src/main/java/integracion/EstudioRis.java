package integracion;

import java.util.List;
import imagen.DatosCreacionImagen;

/** Datos de un estudio intercambiado con el RIS (CU48). */
public record EstudioRis(
        long solicitudId,
        long pacienteId,
        long tipoPruebaId,
        List<DatosCreacionImagen> imagenes) {
}
