package paciente;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

import com.sun.net.httpserver.HttpServer;

import auditoria.AccesosAuditoriaRepositorioMemoria;
import auditoria.AuditoriaAccesosService;
import auditoria.AuditoriaAccesosServiceImpl;
import auditoria.AuditoriaAccesosServidorHttp;
import auditoria.ActividadesRepositorioMemoria;
import auditoria.AuditoriaActividadesService;
import auditoria.AuditoriaActividadesServiceImpl;
import auditoria.AuditoriaActividadesServidorHttp;
import integracion.SistemasHospitalariosRepositorioMemoria;
import integracion.SistemasHospitalariosServiceImpl;
import integracion.SistemasHospitalariosServidorHttp;
import agenda.AgendaMedica;
import agenda.AgendasRepositorioMemoria;
import agenda.AgendasServiceImpl;
import agenda.AgendasServidorHttp;
import agenda.HorarioServicioRepositorioMemoria;
import agenda.HorarioServicioService;
import agenda.HorarioServicioServiceImpl;
import agenda.HorarioServicioServidorHttp;
import agenda.HuecosAgendaRepositorioMemoria;
import agenda.HuecosAgendaService;
import agenda.HuecosAgendaServiceImpl;
import agenda.HuecosAgendaServidorHttp;

import solicitud.ListaEsperaService;
import solicitud.ListaEsperaServiceImpl;
import solicitud.ReglasPrioridadRepositorioMemoria;
import solicitud.ReglasPrioridadService;
import solicitud.ReglasPrioridadServiceImpl;
import solicitud.ReglasPrioridadServidorHttp;
import solicitud.CambiosPrioridadRepositorioMemoria;
import solicitud.PrioridadesService;
import solicitud.PrioridadesServiceImpl;
import solicitud.PrioridadesServidorHttp;
import cita.Cita;
import cita.CitasAdministracionServiceImpl;
import cita.CitasRepositorioMemoria;
import cita.CitasService;
import cita.CitasServiceImpl;
import cita.CitasRealizacionService;
import cita.CitasRealizacionServiceImpl;
import cita.CitasIncidenciasService;
import cita.CitasIncidenciasServiceImpl;
import cita.CitasServidorHttp;
import cita.EstadoCita;
import cita.IdentidadPacienteMemoria;
import cita.IncidenciasRepositorioMemoria;
import cita.PoliticaCitaRepositorioMemoria;
import cita.PoliticaCitaService;
import cita.PoliticaCitaServiceImpl;
import cita.PoliticasCitaServidorHttp;

import imagen.ImagenesRepositorioMemoria;
import imagen.ImagenesService;
import imagen.ImagenesServiceImpl;
import imagen.ImagenesServidorHttp;

import informe.InformesRepositorioMemoria;
import informe.InformesService;
import informe.InformesServiceImpl;
import informe.InformesServidorHttp;
import reporte.OcupacionAgendasServiceImpl;
import reporte.OcupacionAgendasServidorHttp;
import reporte.TiemposEsperaServiceImpl;
import reporte.TiemposEsperaServidorHttp;
import reporte.EstadisticasGlobalesServiceImpl;
import reporte.EstadisticasGlobalesServidorHttp;

import solicitud.ListaEsperaService;
import solicitud.ListaEsperaServiceImpl;
// CU07: incidencias comunicadas por pacientes.
import incidencia.IncidenciasPacienteRepositorio;
import incidencia.IncidenciasPacienteRepositorioMemoria;
import incidencia.IncidenciasPacienteService;
import incidencia.IncidenciasPacienteServiceImpl;
import incidencia.IncidenciasPacienteServidorHttp;

// CU06: historial de pruebas realizadas.
import cita.HistorialPruebasService;
import cita.HistorialPruebasServiceImpl;
import cita.HistorialPruebasServidorHttp;
import encuesta.EncuestasRepositorioMemoria;
import encuesta.EncuestasService;
import encuesta.EncuestasServiceImpl;
import encuesta.EncuestasServidorHttp;

import notificacion.Notificacion;
import notificacion.NotificacionesRepositorioMemoria;
import notificacion.NotificacionesService;
import notificacion.NotificacionesServiceImpl;
import notificacion.NotificacionesServidorHttp;
import notificacion.RecordatoriosRepositorioMemoria;
import notificacion.RecordatoriosServiceImpl;
import notificacion.TemporizadorRecordatorios;
import solicitud.SolicitudesRepositorioMemoria;
import solicitud.SolicitudesService;
import solicitud.SolicitudesServiceImpl;
import solicitud.SolicitudesServidorHttp;
import solicitud.EstadisticasSolicitudesServiceImpl;
import solicitud.EstadisticasSolicitudesServidorHttp;
import solicitud.TemporizadorNecesidadesCitas;
// CU09: pruebas de seguimiento del paciente.
import solicitud.SeguimientosServiceImpl;
import solicitud.SeguimientosServidorHttp;

import tipoprueba.RepositorioTiposPruebaMemoria;
import tipoprueba.TipoPrueba;

/**
 * Arranque del servidor compartido.
 * Los datos se almacenan en memoria.
 */
public class Servidor {

    public static void main(String[] args) throws IOException {

        int puerto = args.length > 0
                ? Integer.parseInt(args[0]) : 8080;

        // 1. Crear los repositorios existentes.
        PacientesRepositorioMemoria pacientes =
                new PacientesRepositorioMemoria();

        RepositorioTiposPruebaMemoria tipos =
                new RepositorioTiposPruebaMemoria();

        SolicitudesRepositorioMemoria solicitudes =
                new SolicitudesRepositorioMemoria();

        // CU17 y CU18: repositorio compartido de imágenes.
        ImagenesRepositorioMemoria imagenes =
                new ImagenesRepositorioMemoria();

        // CU15 y CU16: repositorio de informes de pruebas.
        InformesRepositorioMemoria informes =
                new InformesRepositorioMemoria();

        ReglasPrioridadRepositorioMemoria reglasPrioridad =
                new ReglasPrioridadRepositorioMemoria();

        // CU14 y CU29: repositorios de agendas y huecos.
        // CU01 y CU02: repositorio compartido de citas.
        CitasRepositorioMemoria citas =
                new CitasRepositorioMemoria();
        IncidenciasRepositorioMemoria incidencias =
                new IncidenciasRepositorioMemoria();
        AccesosAuditoriaRepositorioMemoria accesosAuditoria =
                new AccesosAuditoriaRepositorioMemoria();

        IdentidadPacienteMemoria identidadPaciente =
                new IdentidadPacienteMemoria();

        // CU07: repositorio de incidencias del paciente.
        IncidenciasPacienteRepositorio incidenciasPaciente =
                new IncidenciasPacienteRepositorioMemoria();
        NotificacionesRepositorioMemoria notificaciones =
                new NotificacionesRepositorioMemoria();

        // CU36: repositorio de politicas de citacion.
        PoliticaCitaRepositorioMemoria politicaCita =
                new PoliticaCitaRepositorioMemoria();

        // CU29: repositorios de agendas y huecos.
        AgendasRepositorioMemoria agendas =
                new AgendasRepositorioMemoria();

        HuecosAgendaRepositorioMemoria huecos =
                new HuecosAgendaRepositorioMemoria();

        // CU35: configuracion del horario del servicio.
        HorarioServicioRepositorioMemoria horario =
                new HorarioServicioRepositorioMemoria();

        // 2. Datos opcionales para pruebas locales.
        if (args.length > 1 && args[1].equals("--demo")) {

            tipos.guardar(new TipoPrueba(
                    0,
                    "Radiografia",
                    "Tipo de prueba de demostracion",
                    15,
                    false,
                    "",
                    true
            ));

            // Agenda compartida de demostración para CU14 y CU29.
            AgendaMedica agendaDemo = new AgendaMedica();

            agendaDemo.setMedicoId(1L);
            agendaDemo.setFecha(LocalDate.now());
            agendaDemo.setHoraInicio(LocalTime.of(8, 0));
            agendaDemo.setHoraFin(LocalTime.of(14, 0));

            agendas.guardar(agendaDemo);

            System.out.println(
                    "Agenda de demostracion creada: ID "
                    + agendaDemo.getId());

            // CU02: paciente de demostracion.
            Paciente pacienteDemo = new Paciente();

            pacienteDemo.setNombre("Paciente");
            pacienteDemo.setApellidos("Demo");
            pacienteDemo.setDni("12345678Z");
            pacienteDemo.setFechaNacimiento(
                    LocalDate.of(2000, 1, 1));
            pacienteDemo.setTelefono("600123456");
            pacienteDemo.setActivo(true);
            pacienteDemo.setFechaAlta(LocalDate.now());

            pacientes.guardar(pacienteDemo);

            // Vincular el usuario con su paciente.
            identidadPaciente.vincular(
                    "paciente-demo",
                    pacienteDemo.getId());

            // Crear una cita pendiente de confirmacion.
            Cita citaDemo = new Cita();

            citaDemo.setPacienteId(
                    pacienteDemo.getId());
            citaDemo.setMedicoId(1L);
            citaDemo.setTipoPruebaId(1L);
            citaDemo.setFechaHora(
                    LocalDate.now()
                            .plusDays(7)
                            .atTime(10, 0));
            citaDemo.setEstado(
                    EstadoCita.PROGRAMADA);

            citas.guardar(citaDemo);

            notificaciones.guardar(new Notificacion(
                    1L,
                    pacienteDemo.getId(),
                    "Aviso de demostración",
                    "Esta notificación permite comprobar la consulta de CU05.",
                    LocalDateTime.now(),
                    false));

            System.out.println(
                    "CU02 - Usuario: paciente-demo");

            System.out.println(
                    "CU02 - Cita de demostracion: ID "
                    + citaDemo.getId());
        }

        // CU38: repositorio compartido de roles.
        rol.RolesRepositorio rolesRepositorio =
                new rol.RolesRepositorioMemoria();

        // CU42: catálogo en memoria de sistemas hospitalarios.
        SistemasHospitalariosRepositorioMemoria sistemasHospitalarios =
                new SistemasHospitalariosRepositorioMemoria();

        // 3. Crear los servicios.
        PacientesService servicioPacientes =
                new PacientesServiceImpl(pacientes);

        SolicitudesService servicioSolicitudes =
                new SolicitudesServiceImpl(
                        pacientes,
                        tipos,
                        solicitudes
                );

        // CU17: consulta de imágenes de pruebas.
        ImagenesService servicioImagenes =
                new ImagenesServiceImpl(
                        imagenes,
                        solicitudes
                );

        // CU15 y CU16: creación y consulta de informes de pruebas.
        InformesService servicioInformes =
                new InformesServiceImpl(
                        solicitudes,
                        informes,
                        pacientes
                );

        ListaEsperaService servicioListaEspera =
                new ListaEsperaServiceImpl(solicitudes);

        ReglasPrioridadService servicioReglasPrioridad =
                new ReglasPrioridadServiceImpl(reglasPrioridad);

        // CU28: gestión de prioridades con las reglas de CU37.
        PrioridadesService servicioPrioridades =
                new PrioridadesServiceImpl(
                        solicitudes,
                        reglasPrioridad,
                        new CambiosPrioridadRepositorioMemoria()
                );

        // CU04: la cancelación del paciente reutiliza la lógica de CU25.
        CitasAdministracionServiceImpl administracionCitas =
                new CitasAdministracionServiceImpl(
                        citas,
                        solicitudes,
                        pacientes,
                        agendas,
                        huecos
                );

        // CU01, CU02 y CU04: consulta, confirmación y cancelación de citas.
        CitasService servicioCitas =
                new CitasServiceImpl(
                        citas,
                        identidadPaciente,
                        administracionCitas,
                        politicaCita
                );

        CitasRealizacionService servicioCitasMedico =
                new CitasRealizacionServiceImpl(
                        citas,
                        solicitudes
                );
        CitasIncidenciasService servicioIncidencias =
                new CitasIncidenciasServiceImpl(
                        citas,
                        incidencias
                );
        AuditoriaAccesosService servicioAuditoria =
                new AuditoriaAccesosServiceImpl(accesosAuditoria);
        // CU40: auditoría de las actividades de los usuarios.
        AuditoriaActividadesService servicioActividades =
                new AuditoriaActividadesServiceImpl(
                        new ActividadesRepositorioMemoria());
        // CU07: servicio de incidencias del paciente.
        IncidenciasPacienteService servicioIncidenciasPaciente =
                new IncidenciasPacienteServiceImpl(
                        incidenciasPaciente,
                        identidadPaciente,
                        servicioCitas
                );
        // CU06: historial de pruebas realizadas.
        // Reutiliza el servicio de citas existente.
        HistorialPruebasService servicioHistorial =
                new HistorialPruebasServiceImpl(
                        servicioCitas
                );
        // CU08: encuestas de satisfacción del paciente.
        EncuestasService servicioEncuestas =
                new EncuestasServiceImpl(
                        new EncuestasRepositorioMemoria(),
                        identidadPaciente,
                        servicioCitas
                );
        NotificacionesService servicioNotificaciones =
                new NotificacionesServiceImpl(
                        notificaciones,
                        identidadPaciente);

        // CU29: servicio de gestión de huecos.
        HuecosAgendaService servicioHuecos =
                new HuecosAgendaServiceImpl(
                        agendas,
                        huecos
                );

        AgendasServiceImpl servicioAgendas =
                new AgendasServiceImpl(agendas);

        PoliticaCitaService servicioPoliticaCita =
                new PoliticaCitaServiceImpl(politicaCita);

        HorarioServicioService servicioHorario =
                new HorarioServicioServiceImpl(horario);

        // 4. Arrancar el servidor HTTP.
        HttpServer http =
                PacientesServidorHttp.iniciar(
                        servicioPacientes,
                        puerto,
                        servicioAuditoria,
                        servicioActividades
                );

        // Rutas HTTP de solicitudes.
        SolicitudesServidorHttp.registrar(
                http,
                servicioSolicitudes
        );

        // CU21: consulta de estadísticas propias del médico.
        EstadisticasSolicitudesServidorHttp.registrar(
                http,
                new EstadisticasSolicitudesServiceImpl(solicitudes));

        SolicitudesServidorHttp.registrarListaEspera(
                http,
                servicioListaEspera
        );

        // CU17: rutas HTTP de consulta de imágenes.
        ImagenesServidorHttp.registrar(
                http,
                servicioImagenes
        );

        // CU44: generación de reportes de uso.
        reporte.ReportesUsoServidorHttp.registrar(
                http,
                new reporte.ReportesUsoServiceImpl(
                        solicitudes,
                        informes));

        // CU30: informes de ocupación de agendas (D-062).
        OcupacionAgendasServidorHttp.registrar(
                http,
                new OcupacionAgendasServiceImpl(
                        agendas, huecos, citas));

       // CU32: informes de cancelaciones de citas.
       reporte.CancelacionesServidorHttp.registrar(
                http, 
                new reporte.CancelacionesServiceImpl(citas));

        // CU31: informes de tiempos de espera (D-063).
        TiemposEsperaServidorHttp.registrar(
                http,
                new TiemposEsperaServiceImpl(
                        solicitudes, citas));


        //CU43: generación de estadísticas globales del sistema.
        EstadisticasGlobalesServidorHttp.registrar(
                http,
                new EstadisticasGlobalesServiceImpl(
                        pacientes, solicitudes, citas));

        // CU15 y CU16: rutas HTTP de creación y consulta de informes.
        InformesServidorHttp.registrar(
                http,
                servicioInformes
        );

        // CU38: registrar la gestión de roles.
        rol.RolesServidorHttp.registrar(
                http,
                new rol.RolesServiceImpl(rolesRepositorio));

        // CU39: gestión de permisos de los roles de CU38.
        permiso.PermisosServidorHttp.registrar(
                http,
                new permiso.PermisosServiceImpl(
                        rolesRepositorio,
                        new permiso.PermisosRepositorioMemoria()));

        // CU48: intercambio de estudios e imágenes con el RIS.
        integracion.IntercambioRisServidorHttp.registrar(
                http,
                new integracion.IntercambioRisService(
                        sistemasHospitalarios,
                        solicitudes,
                        imagenes,
                        new integracion.RisClienteHttp()));

        // CU45: validación de la identidad operativa con el SSO.
        integracion.IdentidadSsoServidorHttp.registrar(
                http,
                new integracion.IdentidadSsoService(
                        sistemasHospitalarios,
                        new integracion.SsoClienteHttp()));

        // CU47: sincronizar pacientes con el sistema de admisión.
        integracion.SincronizacionAdmisionServidorHttp.registrar(
                http,
                new integracion.SincronizacionAdmisionService(
                        sistemasHospitalarios,
                        pacientes,
                        new integracion.AdmisionClienteHttp()));
        // CU46: intercambio de informes clínicos con la HCE.
        integracion.IntercambioHceServidorHttp.registrar(
                http,
                new integracion.IntercambioHceService(
                        sistemasHospitalarios,
                        informes,
                        new integracion.HceClienteHttp()));

        // CU42: gestión del catálogo de sistemas hospitalarios.
        SistemasHospitalariosServidorHttp.registrar(
                http,
                new SistemasHospitalariosServiceImpl(
                        sistemasHospitalarios));

        ReglasPrioridadServidorHttp.registrar(
                http,
                servicioReglasPrioridad
        );

        // CU28: registrar rutas HTTP de prioridades.
        PrioridadesServidorHttp.registrar(
                http,
                servicioPrioridades
        );

        // CU29: registrar rutas HTTP de huecos.
        HuecosAgendaServidorHttp.registrar(
                http,
                servicioHuecos
        );

        AgendasServidorHttp.registrar(
                http,
                servicioAgendas
        );

        // CU35: registrar la configuracion horaria.
        HorarioServicioServidorHttp.registrar(
                http,
                servicioHorario
        );

        // CU01 y CU02: rutas HTTP de citas del paciente.
        // CU26: agenda médica diaria del personal administrativo (D-077).
        agenda.AgendasAdministracionServidorHttp.registrar(
                http,
                servicioAgendas);

        // CU25, CU33 y CU34: rutas HTTP que usan sus pantallas (D-077).
        cita.CitasAdministracionServidorHttp.registrar(
                http,
                administracionCitas);
        tipoprueba.TiposPruebaServidorHttp.registrar(
                http,
                tipos,
                tipoId -> (int) citas.todas().stream()
                        .filter(c -> c.getTipoPruebaId() == tipoId)
                        .filter(c -> c.getEstado() == EstadoCita.PROGRAMADA
                                || c.getEstado() == EstadoCita.CONFIRMADA)
                        .count(),
                new tipoprueba.RegistroAuditoriaMemoria());
        protocolo.ProtocolosPruebaServidorHttp.registrar(
                http,
                new protocolo.ProtocolosPruebaServiceImpl(
                        new protocolo.ProtocolosPruebaRepositorioMemoria(),
                        id -> tipos.buscarPorId(id).isPresent()));

        CitasServidorHttp.registrar(
                http,
                servicioCitas,
                servicioCitasMedico,
                servicioIncidencias
        );

        // CU07: ruta HTTP para comunicar incidencias.
        IncidenciasPacienteServidorHttp.registrar(
                http,
                servicioIncidenciasPaciente
        );
        // CU06: ruta HTTP del historial de pruebas
        HistorialPruebasServidorHttp.registrar(
                http,
                servicioHistorial
        );
        // CU08: rutas HTTP de las encuestas de satisfacción.
        EncuestasServidorHttp.registrar(
                http,
                servicioEncuestas
        );
        AuditoriaAccesosServidorHttp.registrar(
                http,
                servicioAuditoria
        );

        // CU40: consulta de las actividades de los usuarios.
        AuditoriaActividadesServidorHttp.registrar(
                http,
                servicioActividades
        );

        // CU09 y CU10: rutas HTTP de las pruebas de seguimiento y sus revisiones.
        SeguimientosServidorHttp.registrar(
                http,
                new SeguimientosServiceImpl(
                        solicitudes,
                        identidadPaciente,
                        servicioCitas)
        );

        // CU50: temporizador de necesidades de citas periódicas.
        TemporizadorNecesidadesCitas temporizador =
                new TemporizadorNecesidadesCitas(
                        new solicitud.NecesidadesCitasServiceImpl(
                                solicitudes,
                                citas));
        temporizador.iniciar();

        // CU36: registrar la configuracion de politicas de citacion
        NotificacionesServidorHttp.registrar(
                http,
                servicioNotificaciones
        );

        // CU36: registrar la configuracion de politicas de citacion.
        PoliticasCitaServidorHttp.registrar(
                http,
                servicioPoliticaCita
        );

        // CU49: temporizador de recordatorios automáticos (al arrancar y cada hora).
        TemporizadorRecordatorios temporizadorRecordatorios =
                new TemporizadorRecordatorios(
                        new RecordatoriosServiceImpl(
                                citas,
                                notificaciones,
                                new RecordatoriosRepositorioMemoria()));
        temporizadorRecordatorios.iniciar();

        System.out.println(
                "Servidor escuchando en http://localhost:" + puerto);

        System.out.println("Rutas disponibles:");
        System.out.println("/pacientes");
        System.out.println("/solicitudes");
        System.out.println("/solicitudes/tipos");
        System.out.println("/listas-espera");
        System.out.println("/reglas-prioridad");
        System.out.println("/prioridades");
        System.out.println("/huecos");
        System.out.println("/agendas-realizacion");
        System.out.println("/horarios-servicio");
        System.out.println("/citas");
        System.out.println("/citas/{id}");
        System.out.println("/citas/{id}/confirmar");
        System.out.println("/citas/{id}/realizar");
        System.out.println("/citas/{id}/incidencias");
        System.out.println("/notificaciones");
        System.out.println("CU49: recordatorios automáticos de citas cada "
                + TemporizadorRecordatorios.PERIODO_MINUTOS + " minutos");
        System.out.println("/citas/{id}/cancelar");
        System.out.println("/citas/huecos-libres");
        System.out.println("/citas/{id}/cambiar");
        System.out.println("/politicas-citacion");
        System.out.println("/imagenes?solicitudId={id}");
        System.out.println("/imagenes/{id}");
        System.out.println("POST /imagenes");
        System.out.println("/informes/pendientes");
        System.out.println("POST /informes");
        System.out.println("/informes?pacienteId={id}");
        System.out.println("/informes/{id}");
        System.out.println("/auditoria/accesos");
        System.out.println("/auditoria/actividades");
        System.out.println("/sistemas-hospitalarios");
        System.out.println("POST /sso/validar");
        System.out.println("/permisos");
        System.out.println("/permisos/roles/{id}");
        System.out.println("/permisos/roles/{id}/historial");

        // CU07: comunicar incidencias del paciente.
        System.out.println("/incidencias-pacientes");
        //CU06: consultar historial de pruebas realizadas
        System.out.println("/historial-pruebas");
        //CU09: consultar pruebas de seguimiento
        System.out.println("/seguimientos");
        //CU10: consultar revisiones periodicas
        System.out.println("/seguimientos/revisiones");
        System.out.println("/estadisticas/globales");
        System.out.println("/reportes/cancelaciones");
        System.out.println("POST /admision/sincronizar");
    }
}