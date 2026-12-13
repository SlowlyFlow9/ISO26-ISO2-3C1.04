# Decisiones del proyecto

Este fichero recoge las **decisiones del proyecto que deben poder rastrearse**, con su contexto, alternativas y consecuencias: requisitos, diseño del software, planificación y presupuesto. Cada una tiene un número `D-0xx`, y el código que aplica una decisión de diseño la cita.

Los **acuerdos de funcionamiento del equipo** (reparto de casos de uso, reglas de trabajo, aprobaciones y fechas de reuniones) no están aquí: están en las [actas de la wiki](https://github.com/SlowlyFlow9/ISO26-ISO2-3C1.04/wiki/Acta-de-Reuniones-General), y la gestión de ramas, versiones y releases, en [Gestión de configuración](https://github.com/SlowlyFlow9/ISO26-ISO2-3C1.04/wiki/Gestion-de-configuracion).

## D-001 · Diversificación de requisito
Fecha: 15/10 · It. 0 · Acta: 15/10
Contexto: detectamos que los requisitos que utilizaban la palabra gestión quedaba muy ambigua.
Decisión: dividir dichos requisitos en 4 casos de uso (consultar, modificar, eliminar, añadir).
Consecuencias: sustituida por D-004, que los vuelve a unificar en uno solo.

## D-002 · Notificaciones de las citas
Fecha: 15/10 · It. 0 · Acta: 15/10
Contexto: detectamos que las notificaciones y los recordatorios de los pacientes son un requisito que tienen éstos.
Decisión: añadir dicho requisito a los pacientes

## D-003 · Estructura Maven multimódulo
Fecha: 19/10 · It. 0 · Acta: 19/10 · Issue: #12
Contexto: hay dos aplicaciones, servidor y
cliente, en un mismo repositorio.
Decisión: pom padre radiodiagnostico con dos
módulos: servidor y cliente.
Alternativas: dos repositorios; un solo módulo.
Motivo: un mvn verify construye todo y las
versiones se fijan una vez en el padre.
Consecuencias: cada módulo con su versión; al
cambiar la del padre, actualizar <parent>.

## D-004 · Unificación de requisitos
Fecha: 20/10 · It. 0 · Acta: 20/10
Contexto: al tener 64 requisitos, esto nos impedía hacer una planificación que nos permitiera llegar a tiempo.
Decisión: unificar los requisitos que dividimos de gestión en solo uno, es decir, aquellos que dividimos en 4 ahora pasan a ser solo 1.
Consecuencias: cambiar de nuevo los requisitos de la wiki y el diagrama de casos de uso del cliente.

## D-005 · Atributos de la entidad Paciente
Fecha: 24/10 · It. 1 · Acta: 22/10 · Issue: #20, #23, #26
Contexto: el enunciado no define los datos de un paciente y CU22, CU23 y CU24 comparten la entidad.
Decisión: Paciente tiene id, nombre, apellidos, dni, fechaNacimiento, telefono, email, direccion, numeroTarjetaSanitaria, fechaAlta y activo.
Alternativas: modelar historia clínica y datos de seguro. Motivo: se evita sobreingeniería, eso queda para la integración con HCE.
Consecuencias: CU23 y CU24 usan esta misma entidad; la baja es lógica con activo.

## D-006 · Identificación única por DNI/NIE y tarjeta sanitaria
Fecha: 24/10 · It. 1 · Acta: 22/10 · Issue: #20, #23
Contexto: hay que evitar pacientes duplicados.
Decisión: dni y numeroTarjetaSanitaria son únicos; el alta falla si ya existen y la modificación (CU23) rechaza un dni que pertenezca a otro paciente.
Consecuencias: el servicio lanza PacienteDuplicadoException.

## D-007 · El alta de paciente no crea cuenta de acceso
Fecha: 24/10 · It. 1 · Acta: 22/10 · Issue: #20
Contexto: los pacientes también son usuarios del sistema, pero el RF22 solo habla de dar de alta al paciente.
Decisión: CU22 solo registra los datos del paciente; el acceso se resolverá con SSO / gestión de usuarios.

## D-008 · Baja lógica de los tipos de prueba
Fecha: 26/10 · It. 2 · Acta: 22/10 · Issue: #19, #29
Contexto: desactivar un tipo no debe romper el historial de pruebas ya realizadas.
Decisión: desactivar(id) pone activo = false y no hay borrado físico. El tipo deja de aparecer para prescribir pero se conserva en las pruebas ya realizadas. (propuesta)
Motivo: se conserva el historial y se puede revertir.
Consecuencias: `listar` muestra por defecto solo los activos y el servicio no expone borrado. El mismo criterio se aplica a los protocolos (D-011).

## D-009 · Nombre único de los tipos de prueba
Fecha: 26/10 · It. 2 · Acta: 22/10 · Issue: #19, #29
Contexto: dos tipos con el mismo nombre confundirían al prescribir.
Decisión: el nombre es único, sin distinguir mayúsculas ni espacios sobrantes. (propuesta)
Consecuencias: el servicio normaliza el nombre y el alta o la modificación lanza `TipoPruebaDuplicadoException` si ya existe, igual que en D-006.

## D-010 · Baja de paciente: borrado lógico
Fecha: 27/10 · It. 1 · Acta: 22/10 · Issue: #26
Contexto: la baja no debe perder el historial de pruebas del paciente.
Decisión: la baja pone activo = false y no borra datos; el paciente inactivo no aparece en los listados por defecto ni recibe citas nuevas. No hay reactivación en este CU.
Consecuencias: errores PacienteNoEncontradoException y PacienteYaInactivoException; CU23 no modifica pacientes dados de baja.

## D-011 · Relación entre protocolo y tipo de prueba
Fecha: 26/10 · It. 2 · Acta: 22/10 · Issue: #25
Contexto: CU33 crea la entidad TipoPrueba y CU34 gestiona los protocolos de pruebas.
Decisión: cada ProtocoloPrueba estará asociado a un TipoPrueba existente. La baja del protocolo es lógica, como en D-008. *(propuesta)*
Consecuencias: no se podrá crear un protocolo para un tipo de prueba inexistente y se reutilizará la información definida en CU33.

## D-012 · Separación de información entre tipo de prueba y protocolo
Fecha: 26/10 · It. 2 · Acta: 22/10 · Issue: #25
Contexto: TipoPrueba ya contiene los datos generales definidos en CU33 y CU34 introduce la entidad ProtocoloPrueba.
Decisión: los datos generales de la prueba permanecen en TipoPrueba y ProtocoloPrueba contiene la información específica de realización, como instrucciones de realización, uso de contraste, consentimiento informado y requisitos de seguridad. *(propuesta)*
Consecuencias: se evita duplicar información y CU34 depende de la entidad TipoPrueba creada en CU33.

## D-013 · Validación de formato en cliente y de negocio en servidor
Fecha: 27/10 · It. 2 · Acta: 22/10 · Issue: #19, #28
Contexto: la interfaz de CU33 (tipos de pruebas diagnósticas) puede comprobar datos antes de enviarlos, pero las reglas de negocio (nombre único, duración válida, permisos) también las aplica el servicio.
Decisión: el cliente solo valida el formato (campos obligatorios vacíos, duración mayor que 0); la validación de negocio es siempre la del servidor, y el cliente muestra los errores que este devuelve.
Alternativas: duplicar las reglas de negocio en el cliente.
Motivo: evita reglas repetidas que se desincronicen y garantiza que ninguna regla se salte llamando al servicio directamente.
Consecuencias: cualquier cambio en una regla de negocio se hace solo en el servidor; el cliente debe gestionar y mostrar los errores del servicio. (propuesta)

## D-014 · Confirmación explícita al desactivar un tipo de prueba
Fecha: 27/10 · It. 2 · Acta: 22/10 · Issue: #19, #28
Contexto: desactivar un tipo de prueba es una baja lógica (D-008) que lo retira de la prescripción, y puede haber pruebas pendientes de ese tipo.
Decisión: la interfaz pide confirmación en un diálogo antes de desactivar, y avisa si el servicio indica que hay pruebas pendientes.
Alternativas: desactivar directamente con un solo clic; permitir deshacer después.
Motivo: evita desactivaciones por error y deja claro el efecto antes de aplicarlo.
Consecuencias: el cliente necesita el aviso de pruebas pendientes que devuelve el servidor; la desactivación requiere dos pasos. (propuesta)

## D-015 · Textos de los mensajes de error de la interfaz
Fecha: 27/10 · It. 2 · Acta: 22/10 · Issue: #19, #28
Contexto: el servidor devuelve errores identificables (nombre duplicado, duración inválida, tipo no encontrado, sin permiso) y el cliente tiene que mostrarlos al administrador.
Decisión: pendiente de cerrar con el equipo la redacción exacta de cada mensaje y si se muestran en el propio formulario o en un aviso aparte.
Alternativas: mostrar el mensaje técnico del servidor tal cual; usar textos propios del cliente por cada código de error.
Motivo: pendiente.
Consecuencias: hasta decidirlo, los mensajes son provisionales y puede cambiar el cliente sin afectar al contrato del servidor. (pendiente)

## D-016 · Control de rol sencillo hasta It. 12
Fecha: 27/10 · It. 1 · Acta: 22/10 · Issue: #19, #20, #23, #24, #25, #26, #29
Contexto: la gestión de roles y permisos (CU38 y CU39) llega en la It. 12.
Decisión: hasta entonces cada servicio comprueba el rol de forma simple: Personal administrativo para pacientes, Administrador del Sistema para tipos y protocolos y Médico para prescribir. Los demás roles solo consultan.
Consecuencias: un usuario sin el rol recibe un error de permiso. La comprobación está en un único punto del servicio, para sustituirla en la It. 12 por el control basado en permisos.

## D-017 · Auditoría de las modificaciones
Fecha: 27/10 · It. 1 · Acta: 22/10 · Issue: #23, #29
Contexto: la auditoría completa (CU40 y CU41) llega en la It. 12.
Decisión: cada modificación guarda quién la hizo y cuándo. Modificar un paciente no cambia su historial de pruebas ni de citas.
Consecuencias: en la It. 12 estos datos alimentan la auditoría.

## D-018 · Solicitud de prueba y reparto entre prescripción y cita
Fecha: 27/10 · It. 3 · Acta: 22/10 · Issue: #24
Contexto: CU11, CU12 y CU13 trabajan con las mismas solicitudes.
Decisión: la solicitud es la entidad SolicitudPrueba, compartida por los tres. La indicación clínica, la justificación y la prioridad (urgente, preferente u ordinaria) son obligatorias. El médico prescribe y el personal administrativo gestiona la cita, como procesos separados.
Consecuencias: el estado inicial de la solicitud y los campos definitivos se cierran con el equipo en la It. 3.

## D-019 · Casos de uso planificación
Fecha: 22/10 · It. 0 · Acta: 22/10
Contexto: al tener muchos requisitos , a la hora de planificar no podriamos hacer una iteracion por caso de uso por tema de tiempo.
Decision: agrupar varios casos de uso en una iteración.

## D-020 · Swing como tecnología de la interfaz del cliente de escritorio
Fecha: 27/10 · It. 1 · Acta: 10 · Issue: #20, #37
Contexto: el enunciado fija Java pero no la biblioteca gráfica, y el cliente de escritorio necesita una para sus pantallas (CU22 y siguientes).
Decisión: la interfaz del cliente de escritorio se hace con Swing.
Alternativas: JavaFX; interfaz de consola.
Motivo: viene incluida en el JDK, no añade dependencias al pom y es multiplataforma (Windows, Linux, Mac).
Consecuencias: el cliente de escritorio no sirve para móvil ni web; esos clientes serán aplicaciones aparte contra el mismo servidor, lo que obliga a que la lógica no dependa de Swing (la validación y el contrato PacientesService no lo usan).

## D-021 · Campos obligatorios y validaciones del alta de paciente
Fecha: 27/10 · It. 1 · Acta: 10 · Issue: #20, #36, #37
Contexto: D-005 define los atributos de Paciente pero no cuáles son obligatorios ni qué se valida, y D-013 reparte la validación entre cliente y servidor.
Decisión: son obligatorios nombre, apellidos, dni, fechaNacimiento y telefono; email, direccion y numeroTarjetaSanitaria son opcionales, y la tarjeta es única cuando se informa. El DNI/NIE debe tener formato válido (se comprueba el formato, no la letra de control), el email debe ser válido si se informa y la fecha de nacimiento no puede ser futura. id, fechaAlta y activo los asigna el servidor.
Motivo: los obligatorios son los de la issue #20; la tarjeta puede no estar disponible en el alta y la unicidad se exige solo cuando existe.
Consecuencias: cliente y servidor aplican las mismas reglas; el cliente impide el envío y el servidor lanza DatosInvalidosException aunque se le llame directamente.

## D-022 · Protocolo de comunicación entre cliente y servidor
Fecha: 27/10 · It. 1 · Acta: 10 · Issue: #20, #36, #37
Contexto: el enunciado pide una arquitectura cliente-servidor con clientes de escritorio, móvil y web, pero no fija cómo se comunican.
Decisión: HTTP con JSON. El servidor expone POST /pacientes y responde 201 (paciente creado), 400 (datos inválidos, con la lista de errores), 403 (sin permiso) o 409 (duplicado). El usuario viaja en las cabeceras X-Usuario y X-Rol (D-023). Se usan HttpServer y HttpClient del JDK y Gson para el JSON.
Alternativas: sockets propios; RMI.
Motivo: HTTP es independiente del lenguaje y válido para clientes móviles y web; no necesita un framework.
Consecuencias: Gson es una dependencia nueva, fijada en el pom padre. Cliente y servidor comparten el formato de mensajes pero no código, así que Paciente sigue duplicado en cada módulo. El servidor solo escucha en localhost hasta que exista autenticación real.

## D-023 · Identificación del usuario y comprobación de rol
Fecha: 27/10 · It. 1 · Acta: 10 · Issue: #20, #36, #37
Contexto: D-016 pide comprobar el rol de forma sencilla hasta la It. 12, y el alta de pacientes solo la puede hacer el Personal administrativo. Hace falta decidir cómo sabe el servicio quién llama.
Decisión: cada operación del servicio recibe como primer parámetro el usuario solicitante (con su rol: paciente, médico, personal administrativo o administrador). La comprobación está en un único punto del servidor, que lanza SinPermisoException si el rol no basta. El cliente conoce el usuario actual y no muestra las pantallas que su rol no permite. No hay autenticación real hasta la integración con SSO.
Alternativas: sesión o token de acceso desde ya; integrar el SSO ahora.
Motivo: es lo más simple que cumple D-016 y el SSO queda para su iteración.
Consecuencias: el contrato de PacientesService cambia a crear(solicitante, datos) y se añade SinPermisoException. Sin autenticación real, un cliente puede declarar el rol que quiera; es una limitación aceptada hasta sustituirla por permisos y SSO en la It. 12. El mismo patrón sirve para CU23, CU24 y los demás servicios.

## D-024 · Almacenamiento de los pacientes
Fecha: 27/10 · It. 1 · Acta: 10 · Issue: #20, #36
Contexto: el alta debe dejar al paciente disponible para CU23 y CU24, y hoy se guarda solo en memoria dentro del servicio.
Decisión: el servicio guarda los pacientes a través de una interfaz de repositorio (PacientesRepositorio), con una implementación en memoria por ahora. La base de datos o el fichero concretos se deciden cuando se integre el servidor.
Alternativas: base de datos embebida con JDBC desde ya; ficheros JSON.
Motivo: separa la lógica de negocio del almacenamiento (programación orientada a interfaces, como pide el enunciado) y evita una dependencia que aún no es necesaria.
Consecuencias: los datos se pierden al reiniciar el servidor. CU23 y CU24 usan el mismo repositorio. Cambiar de almacenamiento solo requiere otra implementación de la interfaz.

## D-025 · Características de calidad ISO 25010 de la planificación
Fecha: 29/10 · It. 0 · Acta: 10
Contexto: la planificación debe incluir tres características del modelo de calidad del producto de ISO 25010.
Decisión: incluir Adecuación funcional, Seguridad y Fiabilidad. Adecuación funcional se comprueba en todas las iteraciones; además cada iteración tiene una característica de foco (columna Calidad de la planificación) y la evaluación final se hace en una iteración ItQ siguiendo los cinco pasos de ISO 25040. De ellas se derivan requisitos no funcionales (RNF-AF, RNF-SEG y RNF-FIA), cada uno con su iteración y su forma de medirlo.
Alternativas: Capacidad de uso; Compatibilidad (interoperabilidad); Eficacia de desempeño, Mantenibilidad y Portabilidad.
Motivo: Adecuación funcional, porque trabajamos por casos de uso y esta característica comprueba que cada CU cubre su RF y lo hace correctamente (completitud, corrección y pertinencia funcional). Seguridad, porque se manejan datos de pacientes, informes e imágenes clínicas y hay requisitos que son justo sus subcaracterísticas: roles y permisos (RF38, RF39), auditoría de actividades y accesos a datos clínicos (RF40, RF41) y validación de identidad con SSO (RF45). Fiabilidad, porque el sistema gestiona agendas y citas (RF14, RF25, RF26), intercambia información con sistemas externos (RF46, RF48) y ejecuta procesos automáticos con el temporizador (RF49, RF50), y un fallo afecta directamente a la atención al paciente (madurez, disponibilidad, tolerancia a fallos y recuperabilidad).
Consecuencias: la planificación añade la columna Calidad, un plan de calidad, las iteraciones It13 (integraciones externas) e It14 (procesos automáticos) para RF45 a RF50, y la iteración ItQ de evaluación; el total pasa a 511 horas, 25 días y 15.775 € (15.913 € con las licencias de IA, D-028). Algunos requisitos describen el producto final y en este proyecto se implementan de forma simplificada por D-016, D-023 y D-024 (control de rol sin autenticación real y almacenamiento en memoria). Al terminar el proyecto hay que medir estas tres características en el producto entregado.

## D-026 · Estado inicial de las solicitudes de prueba
Fecha: 08/11/2026 · It. 3 · Acta: 10 · Issue: #24, #42, #43 · Relacionada con CU12, CU13, CU25 y CU27
Contexto: D-018 establece que CU11, CU12 y CU13 comparten la entidad `SolicitudPrueba`, pero deja pendiente definir su estado inicial. Es necesario distinguir entre la prescripción realizada por el médico y la posterior asignación de una cita por el personal administrativo.
Decisión: Toda nueva solicitud de prueba diagnóstica se registrará con el estado inicial `PENDIENTE_CITACION`. Este estado indica que la solicitud médica ya existe, pero todavía no tiene una cita asignada. Los estados se representan mediante el enumerado `EstadoSolicitud`, evitando el uso de cadenas de texto arbitrarias. El identificador y la fecha de creación son asignados por el servidor. El cliente no puede establecer directamente el estado inicial. Esta decisión ya está implementada en CU11.
Alternativas: Utilizar `PENDIENTE` o `SOLICITADA` como estado inicial; representar los estados mediante `String`.
Motivo: `PENDIENTE_CITACION` distingue claramente el proceso de prescripción médica del proceso administrativo de citación. El enumerado evita estados no reconocidos y facilita las validaciones.
Consecuencias: El servidor de CU11 crea las solicitudes con `PENDIENTE_CITACION`, asigna la fecha de creación y guarda la solicitud mediante el repositorio correspondiente. El cliente utiliza el mismo enumerado y muestra el estado en la confirmación de la prescripción. Se han implementado y ejecutado pruebas JUnit del servicio y de la comunicación HTTP. CU12 reutilizará la misma entidad y CU13 deberá definir los estados posteriores y las transiciones permitidas. CU25 y CU27 podrán utilizar las solicitudes pendientes para gestionar citas y listas de espera.
Pendiente de acordar: Los demás estados y sus transiciones, los campos definitivos compartidos con CU12 y CU13, y la relación entre el identificador del médico y la identidad del usuario solicitante.

## D-027 · Tarifa y dedicación para la planificación
Fecha: 13/11 · It. 0 · Acta: 10
Contexto: el enunciado no fija las tarifas del equipo y propone una semana de 40 horas para un consultor humano; la planificación necesita una tarifa y una capacidad.
Decisión: todos los integrantes tienen una tarifa única de 25 €/h y una dedicación de 40 h/semana. La capacidad del equipo es 6 × 40 = 240 h/semana (48 h por día laborable) y los días de cada iteración son sus horas entre 48 h, redondeado hacia arriba.
Alternativas: tarifas distintas por rol (45, 40 y 35 €/h); dedicación de 25 h/semana por persona.
Motivo: simplifica el cálculo y sigue el supuesto del enunciado; es la tarifa de referencia del boletín E.01.02.
Consecuencias: con ninguna iteración por encima de 44 h, cada una ocupa 1 día (22 días en el plan inicial y 25 en el actualizado). Es una duración teórica: el calendario real depende de la dedicación efectiva.

## D-028 · Licencias de IA en el presupuesto
Fecha: 13/11 · It. 0 · Acta: 10
Contexto: el enunciado pide tener en cuenta el coste de las licencias de los modelos de IA.
Decisión: se imputan Claude Pro (22 €/mes) y ChatGPT Pro (24 €/mes), una cuenta de cada una durante tres meses (octubre a diciembre): 3 × (22 + 24) = 138 €. GitHub Copilot (licencia campus) y Visual Paradigm (licencia académica) no suponen coste.
Motivo: es un coste real de producción del proyecto.
Consecuencias: el presupuesto es 15.775 € de personal + 138 € de licencias = 15.913 €.

## D-029 · Fecha de finalización y calendario de liberaciones
Fecha: 13/11 · It. 0 · Acta: 10
Contexto: la planificación debe indicar una fecha de finalización y un calendario de liberaciones.
Decisión: con la capacidad teórica las 25 jornadas terminarían el 12/11/2026; como la dedicación efectiva es menor, la fecha de finalización es la de entrega, el 15/12/2026. Cada hito de fase genera una versión con Semantic Versioning: línea base de la arquitectura (It. 3) v0.3.0, capacidad operacional inicial (It. 14) v0.14.0 y entrega del producto final (It. N) v1.0.0 el 15/12/2026.
Consecuencias: las versiones de los módulos Maven deberán alinearse con este calendario.

## D-030 · Modelado de las pruebas de seguimiento
Fecha: 14/11/2026 · It. 3 · Acta: 10 · Issue: #92 · Relacionada con CU11, CU13, CU25, CU27, CU09 y CU10
Contexto: CU12 permite al médico prescribir pruebas de seguimiento. D-018 establece que CU11, CU12 y CU13 comparten la entidad `SolicitudPrueba`, y D-026 fija el estado inicial `PENDIENTE_CITACION`, pero ninguna define cómo se expresa la periodicidad de un seguimiento ni cómo se añade a la entidad sin afectar al código existente de CU11 y CU13.
Decisión: (1) Una prueba de seguimiento es una `SolicitudPrueba`, no una clase nueva. (2) La periodicidad se expresa con un intervalo (número entero), una unidad (enumerado `UnidadPeriodicidad`: días, semanas o meses) y un número de repeticiones; el intervalo y las repeticiones deben ser mayores que 0, y los tres campos se informan juntos o ninguno. (3) Un seguimiento es una única solicitud con su periodicidad; CU25 asigna las citas y CU27 permite al personal administrativo consultar y filtrar la lista de espera, sin asignar citas. (4) La solicitud puede enlazarse a la prescripción original mediante `solicitudOrigenId`, opcional; si se informa, debe existir y pertenecer al mismo paciente. (5) Los campos nuevos pueden ser nulos, y nulo significa que no es un seguimiento; se mantiene el constructor actual de 9 argumentos y se añade otro más largo. (6) El cliente reutiliza `POST /solicitudes` con los campos opcionales, sin crear una ruta nueva.
Alternativas: crear una clase `SolicitudSeguimiento` aparte; expresar la periodicidad como texto libre; generar una solicitud por cada repetición; modificar el constructor existente; crear una ruta `/solicitudes/seguimiento`.
Motivo: reutilizar la entidad cumple D-018. El enumerado evita valores no reconocidos, como se hizo con `Prioridad` y `EstadoSolicitud`. Mantener el constructor actual evita cambiar el código de CU11 y CU13 y sus tests. Una sola solicitud mantiene la prescripción médica separada del proceso administrativo de citación, como establece D-026.
Consecuencias: `SolicitudPrueba` se amplía en el cliente y en el servidor, y `conId` debe copiar también los campos nuevos. Los tests de CU11 y CU13 no cambian. Los tests de CU12 irán en ficheros propios. CU13 gestionará las solicitudes de seguimiento igual que las demás. CU27 incluye en su lista las solicitudes en estado `PENDIENTE_CITACION`, ordenadas por prioridad, fecha e ID, y ofrece un filtro por prioridad; una solicitud deja de aparecer cuando CU25 la cambia a `CITADA`. CU09 y CU10 mostrarán más adelante los seguimientos al paciente. Las issues del CU12 y su sub-issue de servidor y de cliente deben citar esta decisión.
Pendiente de acordar: Los valores máximos admitidos para el intervalo y las repeticiones, y si CU13 necesita estados propios para los seguimientos.

## D-031 · Gestión de las solicitudes por el médico: estados gestionables (CU13)
Fecha: 18/11/2026 · It. 4 · Acta: 10 · Issue: #99, #109, #110 · Relacionada con CU11, CU12 y CU25
Contexto: CU13 permite al médico consultar, modificar y anular las solicitudes de prueba creadas en CU11 y CU12 (D-018). D-026 define los estados de la solicitud, pero no dice en cuáles se puede modificar o anular.
Decisión: (1) Solo se puede modificar o anular una solicitud en estado `PENDIENTE_CITACION`; en cualquier otro estado el servidor lanza `SolicitudNoGestionableException`. (2) Consultar, modificar y anular exigen el rol Médico (D-016 y D-023). (3) El cliente solo activa los botones Modificar y Anular con una solicitud pendiente de citación, pero la regla la aplica el servidor (D-013).
Alternativas: permitir modificar solicitudes ya citadas; permitir anular una solicitud citada cancelando también su cita.
Motivo: una solicitud citada ya está en manos de CU25; cambiarla desde CU13 dejaría la cita y la solicitud incoherentes.
Consecuencias: CU13 no toca las citas. Una solicitud `CITADA` vuelve a ser gestionable solo si CU25 cancela su cita y la devuelve a `PENDIENTE_CITACION` (D-032). `EstadoSolicitud.permiteGestion()` concentra esta regla.


## D-032 · Gestión de las citas por el personal administrativo (CU25)
Fecha: 21/11/2026 · It. 5 · Acta: 10 · Issue: #126, #127 · Relacionada con CU01, CU11, CU13, CU26 y CU29
Contexto: CU25 permite al personal administrativo dar cita a las solicitudes de prueba (D-026 deja la solicitud en `PENDIENTE_CITACION` hasta que tenga cita). CU01 creó la entidad `Cita`, pero una cita no sabe en qué hueco de agenda está ni de qué solicitud nace, y un hueco de CU29 solo puede estar bloqueado, no ocupado.
Decisión: (1) Un servicio nuevo `CitasAdministracionService`, en el paquete `cita` del servidor, con `asignar`, `reprogramar`, `cancelar`, `listarCitasDePaciente` y `consultarCita`; todas exigen el rol Personal administrativo (D-016 y D-023). (2) La `Cita` guarda `huecoId` y `solicitudId`; un hueco está ocupado si tiene una cita `PROGRAMADA` o `CONFIRMADA`, y «bloqueado» (CU29) no equivale a «ocupado». (3) `asignar` exige una solicitud en `PENDIENTE_CITACION`, un paciente activo (D-010) y un hueco libre (existente, no bloqueado, de una agenda activa); crea la cita `PROGRAMADA` con la fecha y el médico de la agenda y pasa la solicitud a `CITADA`. (4) `reprogramar` mueve una cita `PROGRAMADA` o `CONFIRMADA` a otro hueco libre y la deja `PROGRAMADA`, porque hay que volver a confirmarla. (5) `cancelar` pasa la cita a `CANCELADA`, libera el hueco y devuelve la solicitud a `PENDIENTE_CITACION` si estaba `CITADA`. (6) Una cita cancelada o realizada no se puede reprogramar ni cancelar.
Alternativas: deducir la ocupación por médico, día y hora sin añadir campos a `Cita`; dejar la solicitud en `CITADA` al cancelar; exponer también las rutas HTTP en la misma PR.
Motivo: el vínculo explícito entre cita, hueco y solicitud es más robusto que deducirlo, y devolver la solicitud a `PENDIENTE_CITACION` evita que un paciente se quede sin poder recibir otra cita tras una cancelación.
Consecuencias: `Cita` (CU01) gana dos campos y `CitasRepositorio` un método (`buscarActivaPorHueco`); `SolicitudPrueba` gana `conEstado`, como ya tiene `conId`. El servidor de CU25 no expone rutas HTTP todavía, así que el cliente usará un servicio simulado hasta que se acuerden. Los tests de CU01 no cambian.
Pendiente de acordar: Comprobar si la duración de la prueba debe caber en el hueco, si se debe impedir citar en fechas pasadas y revisar las rutas HTTP.

## D-033 · Configuración de los horarios del servicio (CU35)
Fecha: 23/11/2026 · It. 4 · Acta: 10 · Issue: #134, #135, #136
Contexto: CU35 permite al Administrador del Sistema configurar el horario general del servicio, pero las issues no concretan sus atributos ni las reglas de validación.
Decisión: (1) El horario se representa para los siete días de la semana; cada día puede tener cero o más intervalos. Un día sin intervalos queda cerrado. (2) Cada intervalo tiene una hora de inicio y otra de fin; el inicio debe ser anterior al fin y los intervalos de un mismo día no pueden solaparse, aunque sí pueden ser consecutivos. (3) La configuración inicial contiene los siete días cerrados. (4) Cada modificación registra el nombre del usuario y la fecha y hora del cambio. (5) Solo el rol ADMINISTRADOR puede consultar o modificar el horario. (6) El servidor expone GET y PUT /horarios-servicio mediante HTTP/JSON. (7) El cliente Swing permite indicar intervalos como HH:mm-HH:mm, separados por comas; el cliente valida el formato y el servidor aplica las reglas de negocio.
Alternativas: limitar cada día a un único intervalo; validar también las reglas de negocio en el cliente.
Motivo: admitir horarios con pausas sin duplicar la validación de negocio; el servidor sigue siendo la autoridad para aceptar o rechazar la configuración.
Consecuencias: el horario se almacena en memoria y se pierde al reiniciar el servidor. El cliente y el servidor mantienen sus modelos en sus respectivos módulos. Las ramas de implementación son feature/CU35-servidor y feature/CU35-cliente.


## D-034 · Configuración de las políticas de citación (CU36)
Fecha: 23/11/2026 · It. 5 · Acta: 10 · Issue: #137, #138, #139
Contexto: CU36 permite al Administrador del Sistema configurar las políticas de citación, pero las issues no concretan sus atributos ni sus valores iniciales.
Decisión: (1) La política contiene la antelación mínima para reservar, en horas; la ventana máxima de reserva, en días; la antelación mínima para cancelar, en horas; y el máximo de citas activas por paciente. (2) Los valores iniciales son 0 horas, 90 días, 24 horas y 3 citas activas, respectivamente. (3) Las antelaciones no pueden ser negativas; el máximo de citas activas debe ser positivo; la ventana máxima, convertida a horas, debe superar la antelación mínima; y la antelación de cancelación no puede superar la ventana máxima. (4) Cada modificación registra el nombre del usuario y la fecha y hora del cambio. (5) Solo el rol ADMINISTRADOR puede consultar o modificar la política. (6) El servidor expone GET y PUT /politicas-citacion mediante HTTP/JSON. (7) El cliente valida el formato de los valores; el servidor aplica las reglas de negocio.
Alternativas: dejar los valores iniciales sin definir; aplicar las políticas directamente al flujo de gestión de citas de CU25 en esta misma implementación.
Motivo: disponer de una configuración consultable y válida desde el primer arranque, manteniendo la validación de negocio en el servidor.
Consecuencias: la política se almacena en memoria y se pierde al reiniciar el servidor. CU36 configura y guarda los valores; su aplicación al flujo de reservas y cancelaciones de CU25 queda fuera del alcance de estas issues y requerirá acordarse aparte. Las ramas de implementación son feature/CU36-servidor y feature/CU36-cliente.

## D-035 · Gestión de agendas propias de realización (CU14)
Fecha: 23/11/2026 · It. 4 · Acta: 10 · Issue: #142, #143, #144
Contexto: CU14 permite al médico gestionar agendas de realización, mientras CU26 gestiona la agenda médica diaria y CU29 gestiona sus huecos.
Decisión: CU14 reutiliza `AgendaMedica` y sus datos (`medicoId`, fecha, intervalo horario, observaciones y estado activo), sin cambiar las operaciones administrativas de CU26 ni el contrato de CU29. El médico puede crear, consultar, modificar y eliminar lógicamente solo sus propias agendas. La propiedad la determina el `medicoId` explícito de `Usuario`, enviado en `X-Medico-Id` junto con `X-Usuario` y `X-Rol`; el servidor asigna el médico propietario al crear y lo conserva al modificar, sin confiar en el valor enviado en el cuerpo.
Motivo: se reutiliza el modelo ya consumido por CU29 y se evita duplicar el concepto de agenda; la identidad explícita permite comprobar en el servidor la propiedad de cada agenda.
Consecuencias: CU14 expone operaciones y pantalla separadas de las de CU26. El control de identidad sigue la simplificación temporal de D-023 y no sustituye la autenticación real prevista con SSO.

## D-036 · Modificación y anulación de solicitudes (CU13)
Fecha: 18/11/2026 · It. 4 · Acta: 10 · Issue: #99, #109, #110 · Relacionada con CU11, CU12 y D-031
Contexto: D-031 fija qué solicitudes se pueden gestionar, pero falta definir qué datos puede cambiar el médico y qué se guarda al anular.
Decisión: (1) Al modificar solo cambian la indicación clínica, la justificación, la prioridad y, en un seguimiento, la periodicidad; el paciente, el médico, el tipo de prueba, la fecha, el estado y la solicitud original se conservan. (2) La indicación, la justificación y la prioridad son obligatorias; la periodicidad solo se informa en un seguimiento y completa, con intervalo y repeticiones mayores que 0 (D-030). (3) Anular exige un motivo no vacío; la solicitud pasa a `ANULADA` y se guardan el motivo (`motivoAnulacion`) y la fecha de anulación (`fechaAnulacion`). (4) La solicitud anulada se conserva y no se elimina.
Alternativas: permitir cambiar también el tipo de prueba o el paciente; anular sin motivo; borrar la solicitud al anularla.
Motivo: cambiar el paciente o el tipo de prueba equivale a una solicitud distinta, que debe crearse de nuevo; el motivo y la fecha dejan constancia de por qué se anuló.
Consecuencias: `SolicitudPrueba` gana los campos `motivoAnulacion` y `fechaAnulacion`, nulos si no está anulada, y un constructor más largo. El cliente valida el formato (D-013) y el servidor las reglas de negocio.

## D-037 · Rutas HTTP de la gestión de solicitudes (CU13)
Fecha: 18/11/2026 · It. 4 · Acta: 10 · Issue: #99, #109, #110 · Relacionada con CU11, CU12, D-022 y D-031
Contexto: CU11 y CU12 ya usan `POST /solicitudes`. CU13 necesita rutas para consultar, modificar y anular solicitudes.
Decisión: (1) `GET /solicitudes` devuelve las solicitudes, con los filtros opcionales y combinables `pacienteId`, `estado` y `prioridad`, ordenadas por prioridad, fecha de solicitud e id. (2) `PUT /solicitudes/{id}` modifica los datos permitidos por D-036. (3) `POST /solicitudes/{id}/anulacion` anula la solicitud con el cuerpo `{"motivo": "..."}`. (4) Errores: 403 `SIN_PERMISO`, 404 `NO_ENCONTRADO`, 409 `ESTADO_NO_PERMITIDO` si no está pendiente de citación (D-031) y 400 `DATOS_INVALIDOS`.
Alternativas: una ruta distinta para cada filtro; anular con `DELETE /solicitudes/{id}`.
Motivo: se reutiliza la ruta `/solicitudes` y su formato (D-022); `POST …/anulacion` deja claro que la solicitud se conserva.
Consecuencias: el cliente HTTP construye la consulta con `FiltroSolicitudes.comoParametros()`. CU27 consulta la lista de espera por su ruta propia, `/listas-espera`.
## D-038 · Cambio de prioridad por el personal administrativo (CU28)
Fecha: 28/11/2026 · It. 6 · Acta: 10 · Issue: CU28 (padre, servidor y cliente) · Relacionada con CU13, CU25, CU27, CU37, D-017 y D-031
Contexto: el médico fija la prioridad clínica al prescribir (CU11, CU12) y puede modificarla (CU13). CU28 permite al personal administrativo gestionar prioridades y CU37 permite al administrador configurar reglas de prioridad, pero no se ha definido qué puede cambiar el personal administrativo ni cómo se justifica.
Decisión: (1) El personal administrativo puede cambiar la prioridad (urgente, preferente u ordinaria) de una solicitud en `PENDIENTE_CITACION`; las solicitudes citadas, realizadas o anuladas no se pueden cambiar (D-031). (2) Cada cambio exige una regla de prioridad activa de CU37 y un motivo no vacío, y la nueva prioridad debe ser distinta de la actual. (3) Solo cambia la prioridad; los datos clínicos y el resto de la solicitud se conservan. (4) Cada cambio se guarda en un historial (`CambioPrioridad`) con la prioridad anterior, la nueva, la regla, el motivo, quién lo hizo y cuándo (D-017). (5) CU27 y CU25 usan la prioridad vigente, sin cambios en su código.
Alternativas: cambiar la prioridad sin regla ni motivo; permitir solo subir la prioridad; guardar únicamente la última modificación en la propia solicitud.
Motivo: la regla de CU37 y el motivo justifican cada cambio frente al criterio clínico del médico, y el historial permite saber quién alteró el orden de la lista de espera y por qué.
Consecuencias: `SolicitudPrueba` gana un método `conPrioridad`, como ya tiene `conId` y `conEstado`. Se crean la entidad `CambioPrioridad`, su repositorio en memoria (D-024) y el servicio `PrioridadesService`. CU28 depende del repositorio de reglas de CU37.

## D-039 · Rutas HTTP de la gestión de prioridades (CU28)
Fecha: 28/11/2026 · It. 6 · Acta: 10 · Issue: CU28 (servidor y cliente) · Relacionada con D-022, D-037 y D-038
Contexto: CU28 necesita rutas para consultar las solicitudes pendientes con su prioridad, cambiar la prioridad y consultar el historial.
Decisión: (1) `GET /prioridades?prioridad=` devuelve las solicitudes en `PENDIENTE_CITACION`, ordenadas por prioridad, fecha de solicitud e id, con filtro opcional por prioridad. (2) `PUT /prioridades/{solicitudId}` cambia la prioridad con el cuerpo `{"prioridad": "...", "reglaPrioridadId": ..., "motivo": "..."}`. (3) `GET /prioridades/{solicitudId}/historial` devuelve los cambios del más reciente al más antiguo. (4) `GET /prioridades/reglas` devuelve las reglas de prioridad activas de CU37 (id, nombre, descripción y orden), ordenadas por su orden, para que el personal administrativo elija la regla aplicada; la ruta `/reglas-prioridad` de CU37 solo la puede usar el Administrador. (5) Errores: 403 `SIN_PERMISO`, 404 `NO_ENCONTRADO` si no existe la solicitud o la regla, 409 `ESTADO_NO_PERMITIDO` si la solicitud no está pendiente de citación, 400 `DATOS_INVALIDOS` y 405 `METODO_NO_PERMITIDO`.
Alternativas: añadir las operaciones a `/solicitudes`, compartida con CU11 a CU13; reutilizar `/listas-espera` de CU27.
Motivo: una ruta propia separa la gestión administrativa de la prioridad de la gestión clínica de CU13, que usa `/solicitudes` con el rol Médico.
Consecuencias: el servidor registra un contexto nuevo `/prioridades`, sin cambiar las rutas de CU13, CU27 ni CU37. CU28 lee las reglas del repositorio de CU37 sin modificarlas.

## D-040 · Marcar una prueba como realizada (CU19)
Fecha: 27/11/2026 · It. 5 · Acta: 10 · Issue: #169, #171, #172
Contexto: CU19 permite al médico marcar como realizada una prueba asociada a una cita. Las citas de CU25 pueden estar vinculadas a solicitudes de prueba, y el sistema identifica al médico mediante su rol y su identificador (D-016, D-023 y D-032).
Decisión: solo el médico asignado a la cita puede realizar la operación. Se aceptan citas `PROGRAMADA` o `CONFIRMADA`; la cita pasa a `REALIZADA` y, si está vinculada a una solicitud `CITADA`, esta también pasa a `REALIZADA`. Si la solicitud vinculada no existe o no está `CITADA`, se rechaza la operación sin modificar la cita.
Alternativas: permitir realizar citas en otros estados o actualizar la cita aunque la solicitud vinculada no pueda actualizarse.
Motivo: limitar la transición a citas vigentes y evitar inconsistencias entre la cita y la solicitud.
Consecuencias: el servidor expone `POST /citas/{id}/realizar`. Los cambios de estado se guardan mediante los repositorios existentes.

## D-041 · Registro de incidencias en pruebas (CU20)
Fecha: 27/11/2026 · It. 5 · Acta: 10 · Issue: #170, #174, #175
Contexto: CU20 permite al médico documentar incidencias asociadas a una cita, manteniendo el historial y evitando que el cliente determine quién y cuándo las registró.
Decisión: solo el médico asignado a la cita puede registrar o consultar sus incidencias. Se aceptan todos los estados salvo `CANCELADA`; registrar una incidencia no cambia el estado de la cita. Cada envío crea una incidencia independiente, con descripción obligatoria y fecha y médico asignados por el servidor.
Alternativas: sobrescribir la incidencia previa; aceptar fecha y médico desde el cliente; modificar el estado de la cita al registrar una incidencia.
Motivo: conservar el historial y evitar que el cliente altere los datos de auditoría de la incidencia.
Consecuencias: se exponen `POST /citas/{id}/incidencias` y `GET /citas/{id}/incidencias`; los registros se almacenan en memoria, de acuerdo con D-024.
Pendiente de acordar: La longitud máxima de la descripción.

## D-042 · Gestión de reglas de prioridad (CU37)
Fecha: 28/11/2026 · It. 6 · Acta: 10 · Issue: #192, #193, #194 · Relacionada con D-013, D-016, D-017, D-023, D-038 y D-039
Contexto: CU37 permite al Administrador gestionar las reglas de prioridad. CU28 utiliza las reglas activas para justificar los cambios de prioridad realizados por el personal administrativo.
Decisión: (1) Cada regla tiene identificador, nombre, descripción, orden, estado activo y datos de la última modificación. (2) Solo el rol Administrador puede consultar, crear, modificar y desactivar reglas. (3) El nombre es obligatorio; el orden debe ser positivo; el nombre y el orden son únicos. (4) Las reglas nuevas se crean activas y la desactivación es lógica. (5) Las reglas se almacenan en memoria. (6) CU28 consulta las reglas activas de CU37 y registra la regla seleccionada al cambiar una prioridad. Las reglas no modifican prioridades automáticamente; CU28 permite subirlas o bajarlas según D-038.
Alternativas: aplicar automáticamente estas reglas para cambiar prioridades; eliminar físicamente las reglas.
Motivo: mantener un catálogo administrable y permitir que CU28 registre qué regla justificó cada cambio, sin automatizar decisiones de prioridad.
Consecuencias: CU37 expone `GET` y `POST /reglas-prioridad`, y `GET`, `PUT` y `DELETE /reglas-prioridad/{id}`. El `DELETE` desactiva la regla sin eliminarla. CU28 consulta las reglas activas mediante `GET /prioridades/reglas` (D-039).

## D-043 · Modelo y almacenamiento de imágenes de pruebas (CU17 y CU18)
Fecha: 28/11/2026 · It. 8 · Acta: 10 · Issue: #181, #182, #183, #184, #185, #186
Contexto: RF17 permite al médico consultar imágenes de pruebas y RF18 permite crearlas. Ambos casos de uso necesitan compartir un modelo de datos y un mecanismo de almacenamiento que permita recuperar las imágenes previamente registradas.
Decisión: (1) CU17 y CU18 comparten la entidad `ImagenPrueba`, formada por identificador, identificador de solicitud, nombre, tipo de contenido, contenido en Base64, identificador del médico que registra la imagen y fecha de creación. (2) Se utiliza `ResumenImagenPrueba` para devolver los listados sin incluir el contenido de las imágenes. (3) Las imágenes se almacenan mediante la interfaz `ImagenesRepositorio`, con una implementación en memoria denominada `ImagenesRepositorioMemoria`, siguiendo D-024. (4) Cada imagen debe estar asociada a una solicitud de prueba existente. Una solicitud puede contener varias imágenes. (5) El identificador y la fecha de creación son asignados por el servidor. El médico que registra la imagen se obtiene del usuario solicitante mediante `X-Medico-Id`.
Alternativas: almacenar los archivos directamente en el sistema de ficheros; utilizar una base de datos; almacenar las imágenes en un repositorio externo; devolver el contenido completo de todas las imágenes en cada consulta.
Motivo: reutilizar el modelo y el repositorio evita duplicar funcionalidades entre CU17 y CU18. La interfaz de repositorio permite sustituir el almacenamiento en memoria sin modificar la lógica de negocio. Separar el resumen del contenido completo reduce la cantidad de información transmitida durante las consultas.
Consecuencias: las imágenes se pierden al reiniciar el servidor. El cliente y el servidor mantienen sus respectivos modelos compatibles mediante HTTP/JSON, siguiendo D-022. Las imágenes creadas mediante CU18 quedan disponibles para su consulta mediante CU17.
Pendiente de acordar: La persistencia definitiva de las imágenes y su futura integración con los sistemas externos de información clínica.

## D-044 · Validación, permisos y comunicación de imágenes de pruebas (CU17 y CU18)
Fecha: 28/11/2026 · It. 8 · Acta: 10 · Issue: #181, #182, #183, #184, #185, #186
Contexto: CU17 y CU18 necesitan establecer las operaciones HTTP, los permisos de acceso y las condiciones que debe cumplir una imagen antes de registrarse.
Decisión: (1) Solo el rol Médico puede consultar y registrar imágenes, siguiendo D-016 y D-023. Para registrar imágenes se exige además un identificador de médico positivo, reutilizando el mecanismo de identificación de D-035. (2) Se admiten archivos PNG y JPEG con un tamaño máximo de 5 MiB y 16 millones de píxeles. (3) Se comprueba el contenido real de la imagen, su formato, sus dimensiones y la validez de su nombre. (4) El cliente realiza comprobaciones previas y el servidor aplica la validación definitiva, siguiendo D-013. (5) Se establecen las rutas `GET /imagenes?solicitudId={id}`, `GET /imagenes/{id}` y `POST /imagenes`. Las consultas correctas devuelven HTTP 200 y la creación devuelve HTTP 201. (6) Las pantallas se implementan mediante Swing, siguiendo D-020, y utilizan SwingWorker para evitar bloquear la interfaz durante la lectura de archivos y la comunicación HTTP. (7) El registro no modifica el estado de la solicitud.
Alternativas: admitir cualquier formato de archivo; validar únicamente la extensión; transmitir las imágenes mediante multipart/form-data; utilizar una ruta independiente para cada caso de uso; integrar directamente formatos clínicos como DICOM.
Motivo: limitar los formatos y las dimensiones reduce la posibilidad de registrar archivos incorrectos o excesivamente grandes. La comprobación del contenido real evita aceptar archivos que únicamente tienen una extensión de imagen. Reutilizar HTTP/JSON mantiene la coherencia con las decisiones arquitectónicas existentes.
Consecuencias: el servidor gestiona los errores mediante códigos HTTP 400, 403, 404, 405, 413 y 415. La creación permite seleccionar, previsualizar y registrar imágenes, mientras que la consulta permite obtener el listado y visualizar una imagen individual. El control de acceso es provisional y se basa en los datos declarados por el cliente, sin autenticación real ni comprobación de propiedad de la solicitud.
Pendiente de acordar: La necesidad de admitir DICOM, los estados de solicitud en los que se pueden registrar imágenes y las reglas definitivas de autorización y acceso a información clínica.

## D-045 · Cancelación de citas por el paciente (CU04)
Fecha: 27/11/2026 · It. 7 · Acta: 10 · Issue: #162, #165, #166 · Relacionada con CU01, CU02, CU25, CU27 y CU36
Contexto: CU04 permite al paciente cancelar sus citas. CU25 ya cancela citas desde administración y devuelve la solicitud a `PENDIENTE_CITACION` (D-032), y D-034 define una antelación mínima de cancelación, pero ninguna dice cómo cancela el propio paciente.
Decisión: (1) `CitasService` incorpora `cancelarMiCita(usuario, citaId)`, que exige el rol Paciente (D-016 y D-023) y que la cita sea del paciente; una cita ajena se trata como inexistente, igual que en CU01 y CU02. (2) Solo se puede cancelar una cita `PROGRAMADA` o `CONFIRMADA`; en otro estado se lanza `CitaNoModificableException`. (3) La cancelación reutiliza la de CU25 (`CitasAdministracionServiceImpl.cancelarCita`): la cita pasa a `CANCELADA`, su hueco queda libre y la solicitud vuelve a `PENDIENTE_CITACION`. (4) Se aplica al paciente `cancelacionMinimaHoras` de la política de citación (D-034): si faltan menos horas para la cita, se lanza `CancelacionFueraDePlazoException`; justo en el límite se permite. El personal administrativo no está sujeto a este plazo. (5) Ruta HTTP: `POST /citas/{id}/cancelar`, con 200, 400 (identificador inválido), 403 (sin permiso o sin vinculación), 404 (cita inexistente o ajena), 405 y 409 (`NO_CANCELABLE` o `FUERA_DE_PLAZO`).
Alternativas: no aplicar la política de cancelación al paciente; duplicar la lógica de CU25 en `CitasServiceImpl`; dejar la solicitud en `CITADA` tras la cancelación.
Motivo: reutilizar la cancelación de CU25 evita dos reglas distintas para lo mismo y mantiene la solicitud coherente con su cita. Aplicar el plazo da sentido a la política que configura CU36.
Consecuencias: con los valores iniciales de la política, un paciente no puede cancelar con menos de 24 horas de antelación hasta que el Administrador del Sistema cambie el valor. `CitasServiceImpl` recibe el servicio de administración de citas y el repositorio de políticas, y `Servidor` los crea. El cliente de CU04 consume la ruta nueva.
Pendiente de acordar: Si el plazo debe valer también para el personal administrativo.

## D-046 · Cambio de cita por el paciente (CU03)
Fecha: 27/11/2026 · It. 7 · Acta: 10 · Issue: #161, #163, #164 · Relacionada con CU01, CU02, CU04, CU25, CU29 y CU36
Contexto: RF03 dice que el paciente «solicita el cambio» de una cita. CU25 ya reprograma citas desde administración (D-032), CU29 gestiona los huecos, pero el listado de huecos es solo para el personal administrativo, y D-034 define una política de citación sin aplicar todavía al paciente.
Decisión: (1) El cambio es directo: el paciente elige un hueco libre y la cita se reprograma en el acto, sin petición previa a administración ni entidad nueva. (2) `CitasService` incorpora `listarHuecosLibres(usuario)` y `cambiarMiCita(usuario, citaId, nuevoHuecoId)`; las dos exigen el rol Paciente vinculado a un paciente (D-016 y D-023), y una cita ajena se trata como inexistente. (3) Un hueco libre es el de una agenda activa, no bloqueado y sin cita `PROGRAMADA` o `CONFIRMADA` (D-032); el listado devuelve solo `id`, `medicoId` y `fechaHora`, ordenados por fecha y hora, y excluye los que incumplen la política. (4) Solo se puede cambiar una cita `PROGRAMADA` o `CONFIRMADA`; el cambio reutiliza la reprogramación de CU25 (`CitasAdministracionServiceImpl.reprogramarCita`): la cita pasa al hueco nuevo, el anterior queda libre y la cita queda siempre `PROGRAMADA`, de modo que el paciente tiene que volver a confirmarla con CU02. (5) Se aplica al paciente la política de D-034: la cita actual debe respetar `cancelacionMinimaHoras`, y el hueco nuevo debe respetar `antelacionMinimaHoras` y `antelacionMaximaDias`; si no, se lanza `CambioFueraDePoliticaException`. El personal administrativo no está sujeto a estos plazos. (6) Rutas HTTP: `GET /citas/huecos-libres` y `POST /citas/{id}/cambiar` con el cuerpo `{"huecoId": n}`. Respuestas: 200; 400 (identificador o cuerpo inválidos); 403 (sin permiso o sin vinculación); 404 (cita inexistente o ajena, `HUECO_NO_ENCONTRADO`); 405; 409 (`NO_CAMBIABLE`, `HUECO_NO_DISPONIBLE` o `FUERA_DE_POLITICA`).
Alternativas: que el paciente registre una petición de cambio y administración la resuelva con CU25; que la cita conserve el estado `CONFIRMADA` tras el cambio; no aplicar la política de citación al paciente; reutilizar el listado administrativo de huecos de CU29.
Motivo: el cambio directo evita una entidad y una pantalla de resolución que ningún caso de uso tiene asignadas, y reutilizar la reprogramación de CU25 mantiene una sola regla para mover una cita. Volver a `PROGRAMADA` mantiene la regla de CU25: una cita en otra fecha necesita nueva confirmación. Un listado propio para el paciente evita abrirle el de CU29.
Consecuencias: con los valores iniciales de D-034, el paciente no puede cambiar una cita con menos de 24 horas de antelación ni elegir huecos a más de 90 días, hasta que el Administrador del Sistema cambie la política. `CitasServiceImpl` usa el servicio de administración de citas y el repositorio de políticas que CU04 ya le inyecta. El cliente de CU03 consume las dos rutas nuevas.
Pendiente de acordar: Si el plazo y la ventana deben valer también para el personal administrativo.

## D-047 · Consulta de notificaciones del paciente (CU05)
Fecha: 28/11/2026 · It. 10 · Acta: 10 · Issue: #195, #196, #197 · Relacionada con D-013, D-016, D-022 y D-023
Contexto: CU05 permite al paciente consultar sus notificaciones; el origen, los campos y las operaciones de consulta estaban pendientes de definir.
Decisión: La notificación contiene id, pacienteId, título, mensaje, fechaHora y estado leída/no leída. CU05 ofrece únicamente el listado mediante `GET /notificaciones`: no incluye detalle ni permite crear, modificar, eliminar o marcar notificaciones como leídas. El servidor obtiene el paciente desde la identidad vinculada al usuario y no acepta un pacienteId indicado por el cliente. Se usa almacenamiento en memoria, sin generación automática desde otros casos de uso; el arranque normal no carga notificaciones y el modo `--demo` añade una notificación de ejemplo.
Alternativas: generar notificaciones desde otros casos de uso, persistirlas en una base de datos, añadir consulta de detalle o marcar una notificación como leída.
Motivo: se limita CU05 a la consulta autorizada y se evita inventar productores o reglas que aún no se han acordado.
Consecuencias: el paciente solo recibe sus propias notificaciones. El cliente muestra título, mensaje, fecha y estado de lectura en una tabla Swing, con actualización manual, carga asíncrona y estados de carga, lista vacía y error. Otros casos de uso podrán poblar el repositorio cuando se acuerde su integración.
Pendiente de acordar: El origen definitivo de las notificaciones.

## D-048 · Código de CU15 a CU21 adelantado y retirado; implementación en su iteración
Fecha: 30/11/2026 · It. 8, 9 y 11 · Acta: 10 · Issue: #58, #59, #60 (CU16) · PR: #84 · Relacionada con CU15 a CU21, D-018 y D-043
Contexto: CU15 a CU21 forman parte del plan desde el principio: CU17, CU18, CU19 y CU20 en la iteración 8, CU15 y CU16 en la 9 y CU21 en la 11. El 06 y el 07/11/2026 se integró en `develop` código de varios de ellos (informes, imágenes y marcado de pruebas; por ejemplo los commits `64053ea` de CU15, `c03ed34` de CU16, `734568b` de CU17 y `240659f` de CU19, de JuanMoraga9) antes de que sus iteraciones empezaran, cuando el alcance en curso era CU22, CU23, CU24, CU33, CU34 y CU11.
Decisión: (1) El código se adelantó a su iteración y el 09/11/2026 se retiró de `develop` con la PR #84: 23 ficheros de los paquetes `informe`, `imagen` y `prueba` del servidor y del cliente. (2) Cada caso de uso se implementa desde cero en su iteración, cuando se asigna en un acta, con su issue padre, sus issues de servidor y de cliente y sus PR. (3) El Acta 9 (26/11/2026) asignó CU15 a CU20. CU17, CU18, CU19 y CU20 ya están implementados (PR #187 a #190 y #177 a #180) sin reutilizar el código retirado; CU15 y CU16 están asignados y sin empezar, y CU21 sigue sin asignar.
Alternativas: conservar el código adelantado sin usarlo en `develop`; moverlo a una rama aparte; mantenerlo e integrarlo cuando llegara su iteración.
Motivo: mantener `develop` con el alcance de la iteración en curso, como indica la PR #84, y partir de issues y criterios de aceptación acordados en acta.
Consecuencias: el código retirado solo se conserva en el historial de Git, en los commits citados. El plan sigue contando CU15 a CU21 (RF15 a RF21) en las iteraciones 8, 9 y 11.
## D-049 · Creación de informes de paciente (CU15)
Fecha: 30/11/2026 · It. 9 · Acta: 11 · Issue: CU15 (padre, servidor y cliente) · Relacionada con CU16, CU19, D-017, D-024 y D-040
Contexto: CU15 permite al médico crear el informe de una prueba de radiodiagnóstico. CU19 deja la solicitud en `REALIZADA` (D-040), pero no se ha definido qué pruebas se pueden informar, cuántos informes puede tener una prueba ni qué datos contiene un informe.
Decisión: (1) Solo se puede crear el informe de una solicitud en `REALIZADA`, y cada solicitud tiene como máximo un informe. (2) El informe (`InformePrueba`, paquete `informe`) guarda la solicitud, el paciente y el tipo de prueba copiados de la solicitud, los hallazgos y la conclusión (obligatorios), las recomendaciones (opcionales), quién lo hizo y cuándo; estos dos últimos datos los asigna el servidor (D-017). (3) Los textos tienen como máximo 2000 caracteres. (4) Crear el informe no cambia el estado de la solicitud. (5) Una vez creado, el informe no se modifica. (6) Los informes se guardan en memoria con `InformesRepositorioMemoria` (D-024).
Alternativas: permitir varios informes por solicitud; añadir un estado `INFORMADA` a la solicitud; permitir editar el informe después de crearlo.
Motivo: un único informe por prueba evita versiones contradictorias, y no tocar los estados de la solicitud evita cambios en CU13, CU19, CU25 y CU27.
Consecuencias: se crean `InformePrueba`, `DatosCreacionInforme`, `InformesRepositorio` y `InformesService`. Las pruebas pendientes de informe se obtienen cruzando las solicitudes realizadas con los informes ya creados. CU16 consultará los informes creados aquí.
Pendiente de acordar: si solo puede informar el médico que realizó la prueba y si se permitirán correcciones (adendas) del informe.

## D-050 · Rutas HTTP de la creación de informes (CU15)
Fecha: 30/11/2026 · It. 9 · Acta: 11 · Issue: CU15 (padre, servidor y cliente) · Relacionada con D-013, D-016, D-022, D-023 y D-049
Contexto: el cliente de CU15 necesita obtener las pruebas pendientes de informe y enviar el informe al servidor, y hay que fijar las rutas, los permisos y los errores.
Decisión: (1) Solo el rol Médico puede usar estas operaciones (D-016 y D-023). (2) Rutas con JSON (D-022): `GET /informes/pendientes` devuelve las solicitudes realizadas sin informe, de la más antigua a la más reciente, y `POST /informes` crea el informe con el cuerpo `{"solicitudId": ..., "hallazgos": "...", "conclusion": "...", "recomendaciones": "..."}`. (3) Respuestas: 200 en la consulta, 201 en la creación, 400 datos no válidos, 403 sin permiso, 404 solicitud inexistente, 405 método no permitido y 409 solicitud no realizada o ya informada. (4) El cliente valida solo el formato (prueba seleccionada, textos obligatorios y longitud máxima) y el servidor aplica las reglas de negocio (D-013).
Alternativas: crear el informe con `POST /solicitudes/{id}/informe`; que el cliente filtre las pruebas pendientes a partir de todas las solicitudes.
Motivo: un único contexto `/informes` agrupa todas las operaciones de informes, y CU16 podrá añadir sus consultas en él sin rutas nuevas en otros contextos.
Consecuencias: se crea `InformesServidorHttp`, que se registra en `paciente.Servidor`. CU16 añadirá a este contexto las rutas de consulta. El control de acceso sigue siendo provisional.

## D-051 · Consulta de informes de pacientes (CU16)
Fecha: 01/12/2026 · It. 9 · Acta: 11 · Issue: CU16 (padre, servidor y cliente) · Relacionada con D-016, D-022, D-023, D-043, D-049 y D-050
Contexto: CU16 permite al médico consultar los informes creados en CU15. Hay que fijar cómo se buscan, qué datos devuelve la lista y cómo se piden por HTTP.
Decisión: (1) Solo el rol Médico puede consultar informes (D-016 y D-023). (2) La búsqueda es por paciente, que debe existir, y devuelve un resumen (`ResumenInforme`) sin los textos, del más reciente al más antiguo; el informe completo se pide por su id, como las imágenes de CU17 (D-043). (3) Se amplían `InformesService` e `InformesServidorHttp` de CU15 con `GET /informes?pacienteId={id}` y `GET /informes/{id}` en el mismo contexto `/informes` (D-050). (4) Errores: 400 id no válido, 403 sin permiso, 404 paciente o informe inexistente y 405 método no permitido.
Alternativas: devolver los informes completos en la lista; buscar por nombre o DNI del paciente; rutas en otro contexto.
Motivo: el resumen reduce los datos clínicos que viajan en cada consulta, y reutilizar el servicio y el contexto de CU15 evita duplicar código.
Consecuencias: `InformesServiceImpl` recibe también el repositorio de pacientes. En el cliente se amplían el servicio HTTP y el simulado, y se añade la pantalla de consulta.
Pendiente de acordar: si el médico puede ver solo los informes de sus pacientes y si el paciente podrá consultar los suyos.

## D-052 · Publicación de los diagramas por caso de uso
Fecha: 30/11/2026 · It. 9 · Acta: 10
Contexto: la valoración de la profesora (punto 1.4) pide los diagramas de análisis y diseño de cada caso de uso. La wiki solo tenía los dos diagramas generales de casos de uso (cliente y servidor), hechos con Visual Paradigm, en la página de requisitos.
Decisión: crear en la wiki la página [Diagramas por caso de uso](https://github.com/SlowlyFlow9/ISO26-ISO2-3C1.04/wiki/Diagramas-de-casos-de-uso), con un diagrama por cada caso de uso (actor y relaciones «extend») y, al final, los dos diagramas generales. CU01 a CU44 tienen un solo diagrama, porque en el servidor son los mismos casos de uso invocados por la aplicación cliente; CU45 a CU50 se dibujan aparte porque solo existen en el servidor. Los diagramas se escriben en Mermaid dentro de la propia wiki.
Alternativas: dejar solo los diagramas generales; un diagrama por caso de uso en Visual Paradigm, exportado como imagen; repetir cada diagrama para el servidor y el cliente.
Motivo: Mermaid es texto, se revisa en el historial de la wiki y se actualiza sin exportar imágenes; no repetir los diagramas evita que el cliente y el servidor se contradigan.
Consecuencias: la página de requisitos enlaza a la nueva página en lugar de mostrar las imágenes. Si cambia un caso de uso, se actualizan su diagrama y, si procede, los generales. Los diagramas de clases de análisis y de secuencia de diseño no están en esa página: están en [Análisis y diseño](https://github.com/SlowlyFlow9/ISO26-ISO2-3C1.04/wiki/An%C3%A1lisis-y-dise%C3%B1o) y su alcance se recoge en D-076.

## D-053 · Modelo y almacenamiento de roles (CU38)

Fecha: 03/12/2026 · It. 12 · Acta: pendiente · Issue: #240, #242, #243

Contexto: CU38 permite al administrador gestionar los roles del
sistema. Actualmente los roles están definidos mediante el
enumerado Rol.

Decisión: se crea la entidad RolSistema con identificador,
nombre, descripción, estado activo, indicador de rol básico,
usuario y fecha de última modificación. Se permite consultar,
crear, modificar y desactivar roles personalizados. El nombre
es obligatorio y único, sin distinguir mayúsculas ni espacios
sobrantes. Los nombres de roles inactivos permanecen reservados.
Los cuatro roles básicos no se pueden modificar ni desactivar.
El almacenamiento se realiza mediante RolesRepositorio y su
implementación en memoria. (propuesta)

Alternativas: modificar directamente el enumerado existente;
utilizar almacenamiento persistente; eliminar físicamente roles.

Motivo: mantener la compatibilidad con los casos de uso
anteriores y separar el almacenamiento de la lógica de negocio.

Consecuencias: se conserva el enumerado Rol existente.
Los roles personalizados se almacenan en un catálogo configurable.
Los datos se pierden al reiniciar el servidor.

Pendiente de acordar: ratificación formal del equipo e integración
del catálogo de roles con CU39 y el control de acceso.


## D-054 · Comunicación y permisos de gestión de roles (CU38)

Fecha: 03/12/2026 · It. 12 · Acta: pendiente · Issue: #240, #242, #243

Contexto: el cliente necesita comunicarse con el servicio
de gestión de roles del servidor.

Decisión: solo el Administrador del Sistema puede consultar
y gestionar roles. Se utiliza HTTP/JSON mediante las rutas
GET y POST /roles, y GET, PUT y DELETE /roles/{id}.
DELETE realiza una baja lógica y devuelve 204.
La creación devuelve 201 y las consultas y modificaciones 200.
Los errores utilizan los códigos 400, 403, 404, 405 y 409.
El cliente utiliza Swing y valida el formato de los datos,
mientras que el servidor valida las reglas de negocio.
(propuesta)

Alternativas: crear rutas independientes para cada operación;
duplicar las reglas de negocio en el cliente.

Motivo: mantener la arquitectura y las convenciones del proyecto,
siguiendo D-013, D-020, D-022 y D-023.

Consecuencias: se crean RolesService, RolesServiceImpl
y RolesServidorHttp. CU39 podrá reutilizar el repositorio
de roles.

Pendiente de acordar: ratificación formal del equipo.

## D-055 · Modelo y generación de reportes de uso (CU44)

Fecha: 03/12/2026 · It. 11 · Acta: pendiente · Issue: #241, #244, #245

Contexto: CU44 permite al administrador generar reportes
sobre la utilización del sistema durante un periodo.

Decisión: se crea la entidad ReporteUso con fecha inicial,
fecha final, número de solicitudes registradas, solicitudes
anuladas, informes creados y desglose de actividad por días.

Se reutilizan los repositorios existentes de solicitudes
e informes. Cada operación se contabiliza según su propia
fecha. Los límites del intervalo son inclusivos.
Los días sin actividad no aparecen en el desglose.
Si no existe actividad, los totales son cero.
El reporte no contiene datos personales ni clínicos.
(propuesta)

Alternativas: almacenar reportes en un repositorio propio;
generar reportes a partir de un registro general de auditoría.

Motivo: aprovechar la información existente y evitar
duplicar datos o introducir dependencias innecesarias.

Consecuencias: los reportes se generan bajo demanda.
Los resultados dependen de los datos disponibles en
los repositorios en memoria.

Pendiente de acordar: ratificación formal y ampliación
de indicadores en coordinación con CU40, CU41 y CU43.


## D-056 · Comunicación y permisos de reportes de uso (CU44)

Fecha: 03/12/2026 · It. 11 · Acta: pendiente · Issue: #241, #244, #245

Contexto: el cliente necesita solicitar reportes de uso
al servidor.

Decisión: solo el Administrador del Sistema puede generar
reportes. Se utiliza la ruta GET /reportes/uso con los
parámetros desde y hasta en formato ISO yyyy-MM-dd.

El servidor valida que ambas fechas sean obligatorias
y que la fecha inicial no sea posterior a la final.
Una consulta correcta devuelve HTTP 200.
Los errores utilizan los códigos 400, 403, 404 y 405.

El cliente utiliza Swing y valida el formato de las fechas.
El servidor realiza la validación definitiva y genera
los resultados. (propuesta)

Alternativas: generar los reportes directamente en el cliente;
utilizar una petición POST.

Motivo: mantener la arquitectura HTTP/JSON y la separación
de responsabilidades definida en D-013, D-020 y D-022.

Consecuencias: se crean ReportesUsoService,
ReportesUsoServiceImpl y ReportesUsoServidorHttp.

Pendiente de acordar: ratificación formal del equipo.

## D-057 · Encuesta de satisfacción del paciente (CU08)
Fecha: 04/12/2026 · It. 10 · Acta: pendiente · Issue: #250 (padre), #251 (servidor) y #252 (cliente) · Relacionada con D-016, D-023, D-024 y CU01, CU06 y CU19
Contexto: CU08 permite al paciente valorar su experiencia. Hay que fijar qué se puede valorar, qué datos tiene una encuesta y cuántas veces se puede responder.
Decisión: (1) Solo el rol Paciente responde encuestas, y solo sobre sus propias citas (D-016 y D-023). (2) Se valora una cita en estado `REALIZADA`, y cada cita admite como máximo una encuesta, que no se puede modificar. (3) La encuesta tiene una puntuación entera de 1 a 5, obligatoria, y un comentario opcional de 500 caracteres como máximo; un comentario en blanco se guarda vacío. (4) El servidor asigna el paciente, la fecha y el id. (5) Las encuestas se guardan en un repositorio en memoria (D-024), en el paquete nuevo `encuesta`. (propuesta)
Alternativas: varias preguntas por encuesta (trato, puntualidad, instalaciones); permitir editar la encuesta; valorar cualquier cita, no solo las realizadas; una encuesta por paciente y no por cita.
Motivo: una puntuación única es suficiente para medir la satisfacción y simplifica la interfaz; valorar solo pruebas realizadas y una vez por cita evita valoraciones de servicios no prestados y duplicados.
Consecuencias: `EncuestasServiceImpl` reutiliza `CitasService` de CU01 para comprobar que la cita existe y es del paciente, y la lista de pendientes son las citas realizadas sin encuesta. Una cita inexistente o ajena se trata igual (no encontrada) para no revelar citas de otros pacientes.
Pendiente de acordar: si el personal administrativo o el administrador podrán consultar las encuestas (por ejemplo, en los informes de CU43 o CU44).

## D-058 · Rutas HTTP de las encuestas de satisfacción (CU08)
Fecha: 04/12/2026 · It. 10 · Acta: pendiente · Issue: #251 (servidor) y #252 (cliente) · Relacionada con D-022, D-023 y D-057
Contexto: el cliente necesita listar las pruebas pendientes de valorar y enviar la encuesta por HTTP/JSON (D-022).
Decisión: (1) Contexto `/encuestas`. (2) `GET /encuestas/pendientes` devuelve las citas realizadas del paciente sin encuesta (200). (3) `POST /encuestas` recibe `citaId`, `puntuacion` y `comentario` y devuelve la encuesta creada (201); se rechaza el cuerpo si incluye `id`, `pacienteId` o `fechaHora`. (4) Errores: 400 datos no válidos, 403 sin permiso o paciente no vinculado, 404 cita inexistente o de otro paciente, 409 cita no realizada o ya valorada, 405 método no permitido y 404 ruta desconocida. (propuesta)
Alternativas: `POST /citas/{id}/encuesta` dentro del contexto de citas; devolver 422 para las citas no valorables.
Motivo: un contexto propio evita tocar `CitasServidorHttp`, que es un punto habitual de conflictos, y 409 es el código que ya usa el proyecto para operaciones que chocan con el estado actual.
Consecuencias: `Servidor.java` registra el servicio y las rutas. El cliente de CU08 consume estas dos rutas.

## D-059 · Consulta de las pruebas de seguimiento por el paciente (CU09)
Fecha: 04/12/2026 · It. 10 · Acta: pendiente · Issue: #255 (padre), #256 (servidor) y #257 (cliente) · Relacionada con D-016, D-022, D-023, D-030 y CU10, CU12, CU13 y CU25
Contexto: RF09 y RF10 solo dicen que el paciente ve «sus pruebas de seguimiento» y «sus revisiones periódicas». D-030 deja a CU09 y CU10 la tarea de mostrar los seguimientos al paciente, pero no reparte el alcance entre los dos.
Decisión: (1) CU09 muestra las prescripciones de seguimiento del paciente (qué prueba, cada cuánto, cuántas veces y en qué estado); CU10 mostrará el calendario de cada seguimiento (sus citas y las fechas de las revisiones). (2) Un seguimiento es una `SolicitudPrueba` con periodicidad (D-030); no se crea entidad ni repositorio nuevos. (3) Solo el rol Paciente consulta sus seguimientos (D-016 y D-023). (4) No se muestran los seguimientos `ANULADA`, y sí los `PENDIENTE_CITACION`, `CITADA` y `REALIZADA`. (5) El listado se ordena del más reciente al más antiguo por fecha de solicitud y, a igual fecha, por id. (6) Ruta `GET /seguimientos` (D-022), con 200, 403 si el usuario no es paciente o no está vinculado, 405 si el método no está permitido y 404 si la ruta no existe. (propuesta)
Alternativas: mostrar también los anulados con su motivo; añadir un filtro al `GET /solicitudes` del médico; juntar CU09 y CU10 en una sola pantalla.
Motivo: un seguimiento anulado ya no requiere nada del paciente y le confundiría; una ruta propia evita tocar `SolicitudesServidorHttp` y sus permisos de médico; separar la prescripción (CU09) del calendario (CU10) da a cada caso de uso un alcance claro.
Consecuencias: `SeguimientosServiceImpl` usa `SolicitudesRepositorio.todas()` e `IdentidadPaciente`, y `Servidor.java` registra la ruta. La respuesta es la `SolicitudPrueba` completa, porque son datos del propio paciente; el cliente decide qué columnas muestra. CU10 partirá de este listado.
Pendiente de acordar: si el paciente debe ver los seguimientos anulados.

## D-060 · Revisiones periódicas del paciente (CU10)
Fecha: 04/12/2026 · It. 10 · Acta: pendiente · Issue: #261 (padre), #262 (servidor) y #263 (cliente) · Relacionada con D-022, D-030, D-059 y CU01, CU19 y CU25
Contexto: D-059 deja a CU10 el calendario de cada seguimiento. Pero CU25 solo crea una cita por solicitud (la pasa a `CITADA`), así que las repeticiones siguientes de un seguimiento no tienen cita en el sistema.
Decisión: (1) Las revisiones se calculan al consultarlas, sin entidad ni repositorio nuevos: cada seguimiento no anulado del paciente (D-059) genera tantas `RevisionPeriodica` como repeticiones. (2) La revisión 1 es la cita no cancelada de la solicitud (`Cita.solicitudId`): toma su fecha, su id y su estado (`CITADA`, o `REALIZADA` si la cita está realizada); sin cita es `PENDIENTE_CITA` y sin fecha. (3) La revisión k > 1 es `PREVISTA`, con fecha de la revisión 1 + (k − 1) × intervalo en días, semanas o meses, o sin fecha si la revisión 1 no tiene cita. (4) Ruta `GET /seguimientos/revisiones` en el mismo contexto que CU09, con 200, 403 si el usuario no es paciente o no está vinculado y 405 si el método no está permitido. (propuesta)
Alternativas: crear una cita por cada repetición al citar el seguimiento en CU25; guardar las revisiones en un repositorio propio; tomar la fecha de prescripción como base cuando no hay cita.
Motivo: calcular las revisiones no exige cambiar CU25 ni duplicar datos. Partir de la cita real, y no de la fecha de prescripción, evita mostrar fechas que nadie ha programado.
Consecuencias: `SeguimientosServiceImpl` recibe también `CitasService` (CU01) y `Servidor.java` se lo pasa. Las fechas de las revisiones `PREVISTA` son orientativas y pueden cambiar si se cambia o cancela la cita de la revisión 1.
Pendiente de acordar: si CU25 debe crear una cita por cada repetición del seguimiento.

## D-061 · Consulta de estadísticas de solicitudes del médico (CU21)
Fecha: 05/12/2026 · It. 11 · Acta: 12 · Issue: #266 (padre), #267 (servidor) y #268 (cliente) · Relacionada con D-013, D-016, D-022, D-023, D-024 y D-048
Contexto: RF21 permite al médico consultar estadísticas de sus solicitudes. Es necesario definir qué solicitudes se cuentan, cómo se filtran y qué datos devuelve la consulta.
Decisión: (1) Solo el rol Médico puede consultar estadísticas y debe identificarse mediante su `medicoId` (D-016 y D-023). (2) Se cuentan exclusivamente las solicitudes cuyo `medicoId` coincide con el del solicitante; se incluyen todos los estados, también `ANULADA`. (3) Se agrupa por estado, identificador del tipo de prueba y prioridad, y se devuelve también el total. (4) El filtro de fechas de solicitud es opcional; si se utiliza, deben indicarse `desde` y `hasta` en formato ISO `yyyy-MM-dd`, con ambos límites inclusivos. (5) Se usa `GET /estadisticas/solicitudes` mediante HTTP/JSON. La respuesta contiene únicamente agregados, sin datos personales ni clínicos. Errores: 400 datos no válidos, 403 sin permiso, 404 ruta inexistente y 405 método no permitido.
Alternativas: permitir consultar solicitudes de cualquier médico; excluir las anuladas; exigir siempre un intervalo de fechas; añadir filtros individuales por estado, tipo o prioridad.
Motivo: limitar los resultados a las solicitudes propias del médico protege el alcance de la consulta. Los agregados permiten mostrar las dimensiones requeridas sin exponer información personal o clínica.
Consecuencias: se crean `EstadisticasSolicitudesService`, `EstadisticasSolicitudesServiceImpl` y `EstadisticasSolicitudesServidorHttp`. El servidor genera las estadísticas a partir de `SolicitudesRepositorio` y registra la ruta en `Servidor.java`.

## D-062 · Generación de informes de ocupación de agendas (CU30)
Fecha: 05/12/2026 · It. 11 · Acta: 12 · Issue: #269 (padre), #270 (servidor) y #271 (cliente) · Relacionada con D-016, D-022, D-023, D-024 y D-032
Contexto: RF30 pide generar informes de ocupación de agendas, pero las issues no concretan cómo calcularla ni qué citas y huecos considerar. Las agendas tienen fecha y médico; sus huecos pueden estar bloqueados y las citas pueden estar vinculadas a un hueco (D-032).
Decisión: (1) El informe consulta las agendas, huecos y citas existentes sin modificarlos ni crear datos persistentes. Incluye agendas activas e inactivas cuya fecha esté dentro del periodo. (2) La capacidad de una agenda es el número de huecos no bloqueados; los huecos bloqueados no cuentan como capacidad ni como ocupación. (3) Un hueco cuenta como ocupado si tiene una cita vinculada en estado `PROGRAMADA`, `CONFIRMADA` o `REALIZADA`; las citas `CANCELADA` y las que no estén vinculadas a un hueco no cuentan. (4) El informe devuelve una fila por agenda, con agenda, médico, fecha, huecos ocupados, capacidad y porcentaje de ocupación, calculado como ocupados / capacidad × 100. Si la capacidad es cero, devuelve ocupados y capacidad sin porcentaje. (5) El periodo requiere fecha inicial y final y ambas se incluyen. Se admiten filtros opcionales combinables por médico y agenda. (6) Solo puede consultar el informe el rol Personal Administrativo (D-016). (7) La consulta se expone mediante `GET /reportes/ocupacion-agendas` con HTTP/JSON. Requiere `desde` y `hasta`; admite los filtros opcionales `medicoId` y `agendaId`.
Alternativas: contar únicamente las citas `PROGRAMADA` y `CONFIRMADA` conforme a la ocupación actual de D-032; incluir huecos bloqueados en la capacidad; mostrar solo totales en vez de una fila por agenda.
Motivo: incluir `REALIZADA` permite reflejar la ocupación histórica efectiva; excluir huecos bloqueados evita tratarlos como capacidad disponible; conservar agendas inactivas evita perder información de periodos anteriores.
Consecuencias: el servicio del servidor agregará los datos de agendas, huecos y citas; la ruta HTTP y el cliente consumirán y mostrarán el informe sin alterar esos datos.

## D-063 · Generación de informes de tiempos de espera (CU31)
Fecha: 05/12/2026 · It. 11 · Acta: 12 · Issue: #272 (padre), #273 (servidor) y #274 (cliente) · Relacionada con D-013, D-016, D-022, D-023, D-024, D-026 y D-038
Contexto: RF31 requiere informes de tiempos de espera, pero las issues no concretan cómo calcularlos, qué solicitudes incluir ni cómo tratar las que aún no tienen cita.
Decisión: (1) El informe consulta solicitudes y citas existentes sin modificarlas ni crear datos persistentes. El periodo filtra por `fechaSolicitud`; `desde` y `hasta` son obligatorias y sus límites se incluyen. (2) El tiempo de espera se calcula desde `fechaSolicitud` hasta la fecha y hora de la primera cita vinculada no cancelada (`PROGRAMADA`, `CONFIRMADA` o `REALIZADA`) que corresponda al periodo. Se expresa en días naturales y los promedios se redondean a dos decimales. (3) Se excluyen las solicitudes `ANULADA`. Las solicitudes sin cita válida al cierre del periodo se consideran pendientes y su espera se calcula hasta el final inclusivo de `hasta`; si la cita es posterior al periodo, se consideran pendientes a esa fecha de cierre. Las esperas pendientes se informan por separado y no se mezclan con el promedio de las solicitudes con cita. (4) Los resultados se agrupan por identificador del tipo de prueba y prioridad. Cada grupo devuelve cantidad y promedio de espera con cita, y cantidad y promedio de espera pendiente. Se admiten filtros opcionales combinables por tipo de prueba y prioridad. La respuesta contiene agregados, sin datos personales ni clínicos; una media sin solicitudes correspondientes no se incluye en el JSON. (5) Solo el rol Personal Administrativo puede consultar el informe (D-016). (6) La consulta se expone mediante `GET /reportes/tiempos-espera` con HTTP/JSON y parámetros `desde`, `hasta` y, opcionalmente, `tipoPruebaId` y `prioridad`. Errores: 400 parámetros no válidos, 403 sin permiso, 404 ruta inexistente y 405 método no permitido.
Alternativas: filtrar por fecha de cita en vez de fecha de solicitud; incluir solicitudes anuladas; mezclar pendientes con solicitudes con cita en un único promedio; devolver datos por solicitud en vez de agregados.
Motivo: filtrar por fecha de solicitud permite analizar la espera de la cohorte recibida en el periodo. Separar las esperas pendientes de las cerradas evita mezclar medidas con distinto punto final, y agrupar por tipo y prioridad facilita el análisis sin exponer información personal.
Consecuencias: `TiemposEsperaServiceImpl` consulta `SolicitudesRepositorio` y las citas vinculadas a cada solicitud; se añade `listarPorSolicitud` al repositorio de citas. El endpoint y el cliente usan el mismo contrato agregado.

## D-064 · Auditoría de accesos a datos clínicos (CU41)
Fecha: 06/12/2026 · It. 12 · Acta: pendiente · Issue: #281 (padre), #282 (servidor) y #283 (cliente) · Relacionada con D-016, D-017, D-022, D-023 y D-024
Contexto: CU41 permite al Administrador revisar los accesos a datos clínicos. D-017 registra modificaciones, pero no define la auditoría de consultas ni los datos que debe conservar cada evento.
Decisión: (1) Se registran las consultas permitidas y denegadas a los recursos clínicos existentes. (2) El evento contiene usuario, rol declarado, fecha/hora del servidor, operación, tipo e identificador técnico del recurso y resultado; no contiene el contenido clínico ni los parámetros de consulta. (3) Solo el rol Administrador puede consultar el historial. (4) Los eventos se conservan en memoria conforme a D-024 y se pierden al reiniciar el servidor. (5) La identidad sigue siendo provisional y declarada por las cabeceras, conforme a D-023, hasta la integración con autenticación real.
Alternativas: registrar solo modificaciones; guardar datos clínicos en el evento; persistir los registros en una base de datos.
Motivo: separar auditoría de lecturas (CU41) de auditoría de modificaciones (CU40/D-017), minimizar los datos almacenados y mantener la arquitectura actual en memoria.
Consecuencias: se registran las respuestas 2xx y 403 de las rutas clínicas; el acceso al propio historial queda excluido para evitar autorregistro. Esta solución no proporciona evidencia resistente a manipulación mientras la identidad y el almacenamiento sigan siendo provisionales.
Pendiente de ratificación formal del equipo.


## D-065 · Catálogo de configuración de sistemas hospitalarios (CU42)
Fecha: 07/12/2026 · It. 12 · Acta: pendiente · Issue: #286 (padre), #287 (servidor) y #288 (cliente) · Relacionada con D-016, D-022 y D-024
Contexto: CU42 permite al Administrador configurar otros sistemas hospitalarios, pero el alcance no define qué datos se conservan ni si se realizan conexiones externas.
Decisión: (1) Se administra un catálogo de sistemas hospitalarios con identificador, nombre, tipo, URL y estado activo/inactivo. (2) Solo el Administrador puede consultar, crear y modificar configuraciones. Las nuevas configuraciones se crean activas; la modificación permite cambiar los datos y el estado. (3) La URL debe ser absoluta, usar HTTP o HTTPS y no incluir credenciales, parámetros de consulta ni fragmentos. (4) El catálogo se conserva en memoria conforme a D-024 y se pierde al reiniciar el servidor. (5) Esta iteración no establece conexiones con los sistemas externos ni almacena secretos. (propuesta)
Alternativas: configurar credenciales o parámetros de conexión; probar o establecer conexiones con los sistemas; persistir el catálogo en una base de datos.
Motivo: limitar el caso de uso a la configuración administrativa sin introducir integración real ni secretos antes de definir protocolos y seguridad.
Consecuencias: se expone el catálogo mediante `/sistemas-hospitalarios`; el cliente solo administra sus metadatos y estado.
Pendiente de ratificación formal del equipo.

## D-066 · Gestión de permisos de los roles (CU39)
Fecha: 09/12/2026 · It. 12 · Acta: pendiente · Issue: CU39 (padre, servidor y cliente) · Relacionada con D-016, D-017, D-023 y D-053
Contexto: D-016 dejó para la It. 12 el control basado en permisos, y CU38 (D-053) ya gestiona los roles. Falta definir qué es un permiso y cómo se asigna a un rol.
Decisión: (1) Los permisos son un catálogo fijo (`Permiso`) con una entrada por operación protegida. (2) Se asignan a los roles de CU38 sustituyendo su conjunto completo; la lista vacía los retira todos. (3) Solo se modifican roles personalizados y activos; los cuatro roles básicos tienen permisos fijos. (4) Cada cambio se guarda en un historial con los permisos anteriores, los nuevos, quién y cuándo (D-017). (5) Solo el Administrador puede gestionarlos. (6) Rutas: `GET /permisos`, `GET` y `PUT /permisos/roles/{rolId}` y `GET /permisos/roles/{rolId}/historial`, con errores 400, 403, 404, 405 y 409. (propuesta)
Alternativas: crear permisos desde la aplicación; asignarlos de uno en uno; aplicarlos ya en todos los servicios.
Motivo: un catálogo fijo garantiza que cada permiso corresponde a una operación real, y proteger los roles básicos mantiene los casos de uso ya implementados.
Consecuencias: `ControlAcceso` sigue comprobando el rol en el resto de servicios; los datos se guardan en memoria (D-024).
Pendiente de acordar: la ratificación del equipo y cuándo aplicar los permisos en el resto de servicios.

## D-067 · Generación de informes de cancelaciones de citas (CU32)
Fecha: 09/12/2026 · It. 11 · Acta: 11 · Issue: #291 (padre), #292 (servidor) y #293 (cliente) · Relacionada con D-013, D-016, D-022, D-023, D-024 y D-032
Contexto: RF32 requiere generar informes de cancelaciones de citas, pero las issues no concretan qué citas incluir, qué criterio temporal utilizar ni cómo presentar los resultados. La entidad `Cita` almacena la fecha programada y su estado, pero no la fecha efectiva de cancelación.
Decisión: (1) El informe consulta las citas existentes sin modificarlas ni crear datos persistentes. Se contabilizan exclusivamente las citas en estado `CANCELADA` cuya fecha programada pertenece al periodo seleccionado. (2) El periodo requiere los parámetros `desde` y `hasta` en formato ISO `yyyy-MM-dd`, con ambos límites inclusivos. (3) El informe devuelve el total de cancelaciones y su desglose por días, ordenado cronológicamente. Los periodos sin cancelaciones devuelven un total de cero y una lista vacía. (4) Solo el rol Personal Administrativo puede generar el informe (D-016). (5) La consulta se expone mediante `GET /reportes/cancelaciones` con HTTP/JSON. La respuesta contiene únicamente datos agregados, sin información personal ni clínica. (propuesta)
Alternativas: almacenar la fecha efectiva de cancelación; crear un repositorio específico de cancelaciones; devolver información individual de cada cita cancelada.
Motivo: utilizar la fecha programada permite reutilizar el modelo existente sin modificar la lógica de cancelación de otros casos de uso. El desglose diario facilita el análisis de las cancelaciones sin exponer información personal.
Consecuencias: se amplía `CitasRepositorio` con una operación de consulta general y se incorporan `CancelacionesService`, `CancelacionesServiceImpl`, `CancelacionesServidorHttp` e `InformeCancelaciones`. El servidor registra la ruta en `Servidor.java` y el cliente consume y muestra el informe mediante el mismo contrato HTTP/JSON.

## D-068 · Intercambio de estudios e imágenes con el sistema RIS (CU48)

Fecha: 10/12/2026 · It. 13 · Acta: pendiente · Issue: #314, #315 · Relacionada con D-013, D-016, D-022, D-023, D-024, D-043, D-044 y D-065.

Contexto: RF48 requiere intercambiar estudios e imágenes con el sistema RIS. No se dispone de un sistema RIS hospitalario real ni de un protocolo de integración específico.

Decisión: (1) Se utiliza una integración de prueba mediante HTTP/JSON con un RIS local. (2) Se reutiliza el catálogo de sistemas hospitalarios de CU42 y las solicitudes e imágenes existentes. (3) Se permite enviar estudios y recibir imágenes asociadas a solicitudes existentes. (4) Se comprueba la correspondencia entre estudio, paciente, tipo de prueba y solicitud. (5) Se reutiliza la validación de imágenes PNG y JPEG. (6) Se evita importar nuevamente imágenes idénticas. (7) Solo el Administrador puede iniciar el intercambio. (8) Se exponen las rutas POST /ris/enviar y POST /ris/recibir. El contrato de prueba externo utiliza PUT y GET /estudios/{solicitudId}. (propuesta)

Alternativas: conexión directa con un RIS hospitalario, utilización de un protocolo específico de integración o almacenamiento independiente de los estudios recibidos.

Motivo: comprobar el intercambio de datos y la gestión de errores reutilizando la arquitectura del proyecto, sin acceder a sistemas hospitalarios reales.

Consecuencias: la integración utiliza HTTP local, limita el tamaño de los mensajes a 40 MiB y conserva las imágenes recibidas en el repositorio existente en memoria. Una conexión real requerirá acordar el protocolo y los mecanismos de autenticación y seguridad.

Pendiente de ratificación formal del equipo.

## D-069 · Validación de la identidad operativa con el Sistema SSO (CU45)
Fecha: 10/12/2026 · It. 13 · Acta: pendiente · Issue: #317 (padre) y #318 (servidor) · Relacionada con D-016, D-022, D-023, D-024 y D-065
Contexto: RF45 pide validar la identidad operativa a través del Sistema SSO. No se dispone de un SSO hospitalario real ni de su protocolo, y hasta ahora el rol lo declara el cliente (D-023).
Decisión: (1) Integración de prueba por HTTP/JSON con un SSO local; solo se admite `http://127.0.0.1`. (2) Se usa el primer sistema activo de tipo `SSO` del catálogo de CU42. (3) `POST /sso/validar` recibe `X-Usuario`, `X-Rol` y `Authorization: Bearer <token>`; el servidor consulta `GET {url}/identidad` con ese token, y el SSO responde `usuario` y `rol`. (4) La identidad es válida solo si usuario y rol coinciden exactamente con los declarados. Cualquier rol puede validar la suya. (5) El token no se guarda ni se devuelve, y no se siguen redirecciones. (6) Errores: 400 sin token o mal formado, 401 token rechazado, 403 sin usuario o identidad distinta, 404 ruta inexistente, 405 método no permitido, 502 SSO sin respuesta válida y 503 sin SSO utilizable. (propuesta)
Alternativas: exigir el token del SSO en todas las rutas; usar un protocolo estándar (OpenID Connect o SAML); dejar elegir el sistema SSO en la petición.
Motivo: cumple el caso de uso reutilizando el catálogo de CU42 y la forma de integrar de CU48, sin dependencias nuevas ni tocar las rutas del resto del equipo.
Consecuencias: el resto de rutas siguen confiando en el rol declarado, así que la limitación de D-023 se mantiene. Una conexión real requerirá HTTPS y acordar el protocolo.
Pendiente de acordar: si las demás rutas deben exigir una identidad validada por el SSO.

## D-070 · Generación automática de necesidades de citas periódicas (CU50)

Fecha: 10/12/2026 · It. 14 · Acta: pendiente · Issue: #320 (padre) y #321 (servidor)

Contexto: RF50 exige que el temporizador genere necesidades de citas periódicas, pero no define cuándo se debe generar una nueva necesidad ni cómo evitar repeticiones.

Decisión: (1) El temporizador genera una solicitud normal `PENDIENTE_CITACION` por cada revisión vencida de un seguimiento, enlazada al seguimiento original mediante `solicitudOrigenId`. (2) La nueva solicitud conserva paciente, médico, tipo de prueba, indicación, justificación y prioridad; no conserva la periodicidad para evitar que se genere como otro seguimiento. (3) La primera necesidad se calcula desde una cita inicial no cancelada del seguimiento. Las siguientes se calculan desde la cita activa de la solicitud derivada. (4) Una necesidad vencida solo se genera una vez mientras la solicitud derivada permanezca pendiente o sin cita; al citarse, se permite calcular la siguiente revisión. (5) No se generan necesidades sin una cita inicial activa, para seguimientos anulados o una vez completado el número de repeticiones. (6) Una solicitud derivada anulada permanece en el historial del seguimiento y cuenta como una repetición consumida: el temporizador no la vuelve a generar y continúa con la fecha siguiente. (propuesta)

Alternativas: crear citas directamente, crear una cola independiente de necesidades o repetir desde la fecha de prescripción.

Motivo: reutilizar `SolicitudPrueba` y `CitasRepositorio` permite que el temporizador delegue la asignación posterior en CU25, sin modificar citas existentes ni crear estado duplicado.

Consecuencias: se incorpora `NecesidadesCitasService` en el servidor y el temporizador invoca su generación con la fecha/hora actual.

Pendiente de ratificación formal del equipo.

## D-071 · Versiones -SNAPSHOT en develop y releases por main
Fecha: 10/12/2026 · It. 13 · Acta: pendiente · Relacionada con D-003
Contexto: la profesora ha revisado el versionado. Las releases de iteración eran etiquetas sobre `develop` (salvo la `v0.3.0`, `main` no había recibido ninguna), los módulos tenían versiones cerradas en `develop` y el `pom.xml` raíz seguía en `0.4.0-SNAPSHOT`.
Decisión: (1) Cada módulo conserva su propia versión y en `develop` las tres versiones (raíz y módulos) llevan `-SNAPSHOT`. (2) Las versiones suben una vez por iteración, no en cada PR. (3) Cada iteración se cierra desde la It13 con una release por `main`: rama `release/0.N.0`, raíz a `0.N.0`, módulos sin `-SNAPSHOT`, PR a `main`, etiqueta `v0.N.0` en `main`, release de GitHub con las versiones de servidor y cliente, y PR de vuelta a `develop`. (4) Después, en una rama `chore/`, `develop` pasa a `0.(N+1).0-SNAPSHOT` y cada módulo a su siguiente `-SNAPSHOT`. (5) No se ponen más etiquetas en `develop`; las existentes se conservan como marcas de iteración, no como releases.
Alternativas: seguir subiendo el minor en cada PR añadiendo `-SNAPSHOT`; borrar las etiquetas antiguas.
Motivo: una versión por iteración distingue el desarrollo (`-SNAPSHOT`) de lo publicado y evita que dos PR fusionadas a la vez compartan versión.
Consecuencias: el job `version-del-modulo` del CI pasa a comprobar el `-SNAPSHOT` en `develop` y su ausencia en `main`; cambian la plantilla de PR, el `README` y `CLAUDE.md`. Las PR abiertas que suben una versión deben quitar ese cambio. Se parte de raíz `0.13.0-SNAPSHOT`, servidor `0.21.0-SNAPSHOT` y cliente `0.20.0-SNAPSHOT`.

## D-072 · Auditoría de las actividades de los usuarios (CU40)
Fecha: 10/12/2026 · It. 12 · Acta: pendiente · Issue: CU40 (padre, servidor y cliente) · Relacionada con D-016, D-017, D-023, D-024 y D-064
Contexto: D-017 guarda quién y cuándo en cada modificación, pero no hay un registro central de lo que hace cada usuario. D-064 (CU41) ya audita las consultas a datos clínicos y deja las modificaciones para CU40.
Decisión: (1) Un filtro HTTP añadido a `ServidorHttpAuditable` de CU41 registra en todas las rutas las peticiones `POST` (alta), `PUT` (modificación) y `DELETE` (baja). (2) Cada actividad guarda usuario, rol, fecha del servidor, operación, recurso, id del recurso y resultado: `CORRECTA` (2xx) o `DENEGADA` (403); no guarda el cuerpo de la petición. (3) Los `GET` y las respuestas con otros errores no se registran. (4) Solo el Administrador consulta el registro con `GET /auditoria/actividades`, filtrando por usuario, recurso y fechas; errores 400, 403, 404 y 405. (5) Se guarda en memoria (D-024). (propuesta)
Alternativas: registrar también las lecturas; guardar los datos modificados; registrar las actividades desde cada servicio.
Motivo: un filtro común registra todas las modificaciones sin tocar los servicios, y no guardar el contenido evita duplicar datos clínicos.
Consecuencias: la identidad sigue siendo la declarada en las cabeceras (D-023), así que el registro no es una prueba fiable frente a un cliente malicioso. Los datos se pierden al reiniciar el servidor.
Pendiente de acordar: la ratificación del equipo y si se registran también las peticiones rechazadas con otros errores (400, 404 y 409).

 ## D-073 · Sincronización de los datos de los pacientes con el Sistema de admisión (CU47)
Fecha: 10/12/2026 · It. 13 · Acta: 12 · Issue: #326 (padre) y #327 (servidor) · Relacionada con D-013, D-016, D-022, D-023, D-024 y D-065
Contexto: RF47 requiere sincronizar los datos de los pacientes con el Sistema de admisión, pero las issues no concretan el protocolo de comunicación, los datos intercambiados ni cómo identificar a los pacientes existentes. No se dispone de un sistema de admisión hospitalario real.
Decisión: (1) Se utiliza una integración de prueba mediante HTTP/JSON con un sistema de admisión local, reutilizando el catálogo de sistemas hospitalarios de CU42. (2) La sincronización consulta los datos demográficos de los pacientes del sistema externo y los incorpora al repositorio existente. (3) Los pacientes se identifican mediante su DNI o NIE, evitando crear registros duplicados. Si el paciente existe, se actualizan los datos permitidos sin modificar su identificador interno ni su estado de alta o baja. (4) Los datos recibidos se validan antes de modificar el repositorio. Los errores de comunicación y las respuestas externas inválidas no deben producir modificaciones parciales. (5) Solo el rol Administrador puede iniciar la sincronización (D-016). (6) La operación se expone mediante `POST /admision/sincronizar` con HTTP/JSON y devuelve un resumen de los pacientes incorporados, actualizados y sin cambios. (7) Solo se utilizan sistemas locales de prueba y datos ficticios. (propuesta)
Alternativas: realizar una integración bidireccional; utilizar un protocolo hospitalario específico; almacenar los pacientes externos en un repositorio independiente.
Motivo: reutilizar el modelo de pacientes y el catálogo de sistemas hospitalarios permite comprobar la sincronización sin duplicar información ni introducir dependencias de sistemas hospitalarios reales. La identificación mediante DNI o NIE facilita la correspondencia entre registros.
Consecuencias: se incorpora un servicio de sincronización en el paquete `integracion` que reutiliza los repositorios y validaciones de pacientes existentes. Se registra la ruta en `Servidor.java`. No se modifica el módulo cliente. Una integración real requerirá acordar el protocolo de comunicación, la identificación de pacientes y los mecanismos de autenticación y seguridad.

## D-074 · Intercambio de informes clínicos con la HCE (CU46)
Fecha: 10/12/2026 · It. 13 · Acta: pendiente · Issue: #324 (padre) y #325 (servidor) · Relacionada con D-016, D-022, D-023, D-024 y D-065
Contexto: RF46 requiere intercambiar informes clínicos con la Historia Clínica Electrónica (HCE), pero no se dispone de una HCE real ni se especifica un protocolo de integración.
Decisión: (1) Se utiliza una integración de prueba mediante HTTP/JSON con una HCE configurada en el catálogo de sistemas hospitalarios de CU42; solo se admiten direcciones de 127.0.0.1. (2) Se selecciona una HCE activa de tipo HCE; si hay varias, se elige la de menor identificador. (3) Solo el rol Administrador puede iniciar el intercambio (D-016). (4) Se pueden enviar informes de prueba existentes mediante POST /hce/informes/{informeId}/enviar y consultar los informes remotos de un paciente mediante GET /hce/pacientes/{pacienteId}/informes. (5) Los informes recibidos se devuelven sin persistir y se valida que correspondan al paciente solicitado. (propuesta)
Alternativas: integrar una HCE real; guardar localmente los informes recibidos; permitir elegir la HCE en cada petición.
Motivo: permite probar el intercambio reutilizando los informes existentes y el catálogo de CU42, sin depender de un sistema hospitalario real ni duplicar datos clínicos.
Consecuencias: una integración real requerirá acordar el protocolo, la autenticación y la seguridad de la comunicación.
Pendiente de acordar: la ratificación del equipo y el contrato para conectar con una HCE real.

## D-075 · Generación de recordatorios automáticos (CU49)
Fecha: 11/12/2026 · It. 14 · Acta: pendiente · Issue: #329 (padre) y #330 (servidor) · Relacionada con D-024, D-047 y D-070
Contexto: RF49 pide que el temporizador genere recordatorios automáticos, pero no dice de qué, cuándo ni cómo llegan al paciente. D-047 (CU05) dejó pendiente el origen de las notificaciones.
Decisión: (1) El temporizador genera un recordatorio para cada cita `PROGRAMADA` o `CONFIRMADA` que empieza en las próximas 24 horas; las canceladas, realizadas o pasadas no lo reciben. (2) El recordatorio es una notificación de CU05 para el paciente de la cita, con su fecha y hora y sin datos clínicos. (3) Cada cita recibe como máximo un recordatorio; las citas avisadas se guardan en memoria (D-024). (4) El temporizador se ejecuta al arrancar el servidor y después cada hora, como el de CU50 (D-070). (5) Solo tiene parte de servidor y no tiene ruta HTTP: el paciente lo ve con `GET /notificaciones`. (propuesta)
Alternativas: avisar por correo o SMS; enviar varios recordatorios por cita; crear una entidad de recordatorio aparte.
Motivo: reutilizar las notificaciones de CU05 hace que el paciente vea los recordatorios sin cambiar el cliente, y resuelve el origen de las notificaciones pendiente en D-047.
Consecuencias: al reiniciar el servidor se pierde el registro de citas avisadas, así que una cita próxima podría recibir un segundo recordatorio. El repositorio de notificaciones de CU05 asigna un id a las notificaciones que llegan con id 0. El aviso por correo o SMS queda fuera del alcance.
Pendiente de acordar: la ratificación del equipo y si la antelación de 24 horas es la adecuada.




## D-076 · Alcance de los diagramas de análisis y diseño (10 casos de uso principales)
Fecha: 10/12/2026 · It. 13 · Acta: pendiente · Relacionada con D-022 y D-052
Contexto: la profesora ha pedido, para cada caso de uso o por lo menos para los principales, el diagrama de clases de análisis y el de secuencia del diseño. La wiki solo tenía los diagramas de casos de uso (D-052) y quedan cinco días para la entrega del 15/12/2026.
Decisión: (1) Se hacen el diagrama de clases de análisis y el de secuencia de diseño solo de 10 casos de uso: CU22, CU11, CU13, CU14, CU29, CU02, CU03, CU19, CU18 y CU15. (2) Se eligen los que recorren el proceso principal del servicio, desde el alta del paciente hasta el informe de la prueba, y que están implementados de extremo a extremo (pantalla, servicio HTTP, servidor y repositorio). (3) Los diagramas de secuencia usan las clases y los métodos reales del código y muestran el camino principal y los errores más relevantes, no todas las excepciones. (4) Se escriben en Mermaid en la página [Análisis y diseño](https://github.com/SlowlyFlow9/ISO26-ISO2-3C1.04/wiki/An%C3%A1lisis-y-dise%C3%B1o) de la wiki, igual que los diagramas de D-052.
Alternativas: dibujar los diagramas de los 50 casos de uso; dibujar solo el diagrama de secuencia; hacerlos con Visual Paradigm y exportarlos como imagen.
Motivo: el plazo no permite documentar los 50 casos, y la mayoría repite el mismo patrón (pantalla, servicio HTTP, servidor y repositorio en memoria, D-022 y D-024), así que estos 10 cubren las variantes: alta con validación, modificación y anulación según el estado, agenda y huecos, citas del paciente, realización de la prueba, imágenes e informes.
Consecuencias: el resto de casos de uso no tiene diagrama de análisis ni de diseño. Si se amplía, los nuevos diagramas se añaden a la misma página y se actualiza esta decisión.
Pendiente de ratificación formal del equipo.


## D-077 · Rutas HTTP y clientes de CU25, CU26, CU33 y CU34, y arranque de CU35
Fecha: 13/12/2026 · It. 14 · Acta: pendiente · Relacionada con D-022, D-023, D-032 y D-070
Contexto: al revisar la entrega se vio que CU26 y CU35 no tenían forma de arrancar su pantalla y que CU25, CU26, CU33 y CU34 solo funcionaban con datos simulados, porque el servidor no tenía rutas HTTP para ellos (D-032 las dejó pendientes en CU25).
Decisión: (1) El servidor expone `/citas-administracion` (CU25), `/agendas-medicas` (CU26), `/tipos-prueba` (CU33) y `/protocolos` (CU34), con las cabeceras de D-023, y el cliente tiene un servicio HTTP para cada uno. (2) El servicio de CU25 del servidor gana `listarSolicitudesPendientes` y `listarHuecosLibres`, que el cliente ya usaba. (3) CU33 cuenta como pruebas pendientes las citas `PROGRAMADA` o `CONFIRMADA` de ese tipo; la pantalla avisa y pide confirmación antes de desactivar. (4) Las pantallas de CU25, CU26, CU33, CU34 y CU35 se arrancan contra el servidor, por defecto en `http://localhost:8080`. (5) El temporizador de CU50 registra el fallo de una ejecución y sigue con las siguientes, como el de CU49.
Alternativas: entregar con las pantallas en datos simulados y documentarlo en el manual.
Motivo: un caso de uso que no se puede arrancar o que no guarda en el servidor no está terminado en un sistema cliente-servidor.
Consecuencias: los servicios simulados se conservan para las pruebas. Los protocolos y la auditoría de tipos de prueba se guardan en memoria, como el resto de datos (D-024).
Pendiente de acordar: la ratificación del equipo.
