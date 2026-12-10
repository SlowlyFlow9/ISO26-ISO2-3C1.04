package integracion;

import java.util.List;

import paciente.SinPermisoException;
import paciente.Usuario;

public interface SistemasHospitalariosService {

    List<SistemaHospitalario> listar(Usuario usuario)
            throws SinPermisoException;

    SistemaHospitalario crear(
            Usuario usuario,
            DatosSistemaHospitalario datos)
            throws SinPermisoException;

    SistemaHospitalario modificar(
            Usuario usuario,
            long id,
            DatosSistemaHospitalario datos)
            throws SinPermisoException;
}
