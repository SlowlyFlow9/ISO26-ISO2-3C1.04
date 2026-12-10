package integracion;

import java.util.List;

import paciente.DatosInvalidosException;
import paciente.SinPermisoException;
import paciente.Usuario;

public interface SistemasHospitalariosService {

    List<SistemaHospitalario> listar(Usuario solicitante)
            throws SinPermisoException;

    SistemaHospitalario crear(
            Usuario solicitante,
            DatosSistemaHospitalario datos)
            throws SinPermisoException, DatosInvalidosException;

    SistemaHospitalario modificar(
            Usuario solicitante,
            long id,
            DatosSistemaHospitalario datos)
            throws SinPermisoException, DatosInvalidosException,
            SistemaHospitalarioNoEncontradoException;
}
