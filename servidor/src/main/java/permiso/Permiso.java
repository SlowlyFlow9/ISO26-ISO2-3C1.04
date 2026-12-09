package permiso;

import java.util.List;
import java.util.Map;

import paciente.Rol;

/**
 * CU39 - Permiso del catalogo fijo del sistema (D-066): una entrada por cada operacion protegida.
 * El catalogo no se crea ni se modifica desde la aplicacion.
 */
public record Permiso(
        String codigo,
        String nombre,
        String descripcion) {

    /** Catalogo de permisos, en el orden en que se muestra. */
    public static final List<Permiso> CATALOGO = List.of(
            new Permiso("CITAS_PROPIAS_CONSULTAR", "Consultar sus propias citas",
                    "El paciente consulta, confirma, cambia o cancela sus citas"),
            new Permiso("PACIENTES_GESTIONAR", "Gestionar pacientes",
                    "Dar de alta, modificar y dar de baja a pacientes"),
            new Permiso("CITAS_GESTIONAR", "Gestionar citas y agendas",
                    "Gestionar las citas de los pacientes, las agendas y los huecos"),
            new Permiso("PRIORIDADES_GESTIONAR", "Gestionar listas de espera y prioridades",
                    "Consultar las listas de espera y cambiar prioridades"),
            new Permiso("SOLICITUDES_PRESCRIBIR", "Prescribir y gestionar solicitudes",
                    "Prescribir pruebas diagnósticas y de seguimiento y gestionarlas"),
            new Permiso("PRUEBAS_REALIZAR", "Realizar pruebas e imágenes",
                    "Marcar pruebas como realizadas, registrar incidencias e imágenes"),
            new Permiso("INFORMES_CREAR", "Crear informes de paciente",
                    "Redactar el informe de una prueba realizada"),
            new Permiso("INFORMES_CONSULTAR", "Consultar informes de pacientes",
                    "Consultar los informes de un paciente"),
            new Permiso("CONFIGURACION_GESTIONAR", "Configurar el sistema",
                    "Tipos de prueba, protocolos, horarios, políticas y reglas de prioridad"),
            new Permiso("ROLES_PERMISOS_GESTIONAR", "Gestionar roles y permisos",
                    "Gestionar los roles del sistema y sus permisos"),
            new Permiso("AUDITORIA_CONSULTAR", "Consultar auditorías",
                    "Consultar las actividades de los usuarios y los accesos a datos clínicos"));

    /** Permisos fijos de los cuatro roles basicos, equivalentes al control por rol de D-016. */
    public static final Map<String, List<String>> PERMISOS_BASICOS = Map.of(
            Rol.PACIENTE.name(), List.of("CITAS_PROPIAS_CONSULTAR"),
            Rol.MEDICO.name(), List.of("SOLICITUDES_PRESCRIBIR", "PRUEBAS_REALIZAR",
                    "INFORMES_CREAR", "INFORMES_CONSULTAR"),
            Rol.PERSONAL_ADMINISTRATIVO.name(), List.of("PACIENTES_GESTIONAR", "CITAS_GESTIONAR",
                    "PRIORIDADES_GESTIONAR"),
            Rol.ADMINISTRADOR.name(), List.of("CONFIGURACION_GESTIONAR", "ROLES_PERMISOS_GESTIONAR",
                    "AUDITORIA_CONSULTAR"));

    /** Indica si el codigo pertenece al catalogo. */
    public static boolean existe(String codigo) {
        return codigo != null && CATALOGO.stream().anyMatch(p -> p.codigo().equals(codigo));
    }
}
