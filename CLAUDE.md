# Contexto del proyecto para asistentes de IA

Este fichero resume lo que una IA necesita saber para trabajar en este repositorio.
Las personas del equipo deben leer también el [README](README.md).

## Qué es
Sistema de gestión de radiodiagnóstico e imagen médica (proyecto de Ingeniería del Software II, UCLM,
grupo 3C1.04). Maven multimódulo con Java 21:

- `servidor/`: servicios de negocio, repositorios en memoria (D-024) y rutas HTTP/JSON con el
  `HttpServer` del JDK y Gson (D-022).
- `cliente/`: pantallas Swing (D-020), servicios HTTP del cliente y servicios simulados.

Paquetes funcionales (iguales en los dos módulos): `agenda`, `cita`, `imagen`, `incidencia`,
`notificacion`, `paciente`, `protocolo`, `solicitud`, `tipoprueba`.

## Comandos
- Compilar y probar todo: `mvn clean verify` (JUnit 5 y JaCoCo; el umbral es del 75 % de líneas).
- Un solo módulo: `mvn -pl servidor clean verify` o `mvn -pl cliente clean verify`.
- Servidor: clase `paciente.Servidor` (admite `--demo`). Algunos tests de Swing abren ventanas y
  necesitan pantalla: el CI usa `xvfb-run`.

## Convenciones del código
- Validación de formato en el cliente y reglas de negocio en el servidor (D-013).
- Control de acceso sencillo por rol con `ControlAcceso.exigir` (D-016). Roles: `PACIENTE`, `MEDICO`,
  `PERSONAL_ADMINISTRATIVO`, `ADMINISTRADOR`. La identidad viaja en las cabeceras `X-Usuario` y
  `X-Rol` (D-023) y cada operación recibe al solicitante.
- Entidades inmutables o con copia; los repositorios en memoria sustituyen a la base de datos.
- Las pantallas Swing ponen nombre (`setName`) a los componentes para poder probarlas, e inyectan
  los diálogos para que los tests no abran ventanas.
- Cada caso de uso tiene tests de servicio, de HTTP y, en el cliente, de la pantalla.
- Comentarios y mensajes en español. Cada regla de negocio lleva al menos un test.

## Decisiones
- Toda decisión de diseño se registra en `DECISIONS.md` con formato `D-0xx` y la cita en el código
  que la aplica, por ejemplo `(D-045)`. Antes de crear una, **mira el último número usado** y toma el
  siguiente: ya hubo números duplicados.
- Las decisiones nuevas se marcan como `(propuesta)` y con `Acta: pendiente` hasta que el equipo las ratifique.

## Reglas para una IA que trabaja aquí
- No ejecutes `git add`, `commit`, `push` ni crees ramas o PR: lo hace la persona del equipo con su
  cuenta de la universidad. Propón los comandos con rutas concretas, nunca `git add .`.
- Empieza a escribir código solo cuando la rama del caso de uso ya existe.
- Deja constancia del uso de IA en la descripción de la PR (plantilla): qué hizo la IA y qué revisó
  la persona. No añadas líneas de coautoría a los commits.
- Comprueba con `mvn clean verify` antes de dar algo por terminado e informa del resultado real,
  incluyendo lo que no has podido comprobar.
- No toques `target/` ni subas ficheros generados (`._*`, `.DS_Store`, copias de iCloud `Nombre 2.java`).

## Versiones
Cada módulo tiene su propia versión en su `pom.xml`. Si una PR modifica `src/main` de un módulo, sube el
minor de la versión de ese módulo (por ejemplo `0.4.0` a `0.5.0`) en esa misma PR e indícalo en la plantilla.
El `pom.xml` raíz lleva la versión del proyecto y solo cambia en la release final a `main` (`v1.0.0`).
Cada iteración se cierra con una release `v0.N.0` (etiqueta y release de GitHub, sin tocar los `pom.xml`),
que crea el coordinador o el secretario: una IA no crea etiquetas ni releases.

## Flujo de trabajo
Git Flow: `feature/CUxx-servidor` y `feature/CUxx-cliente` salen de `develop`, se fusionan por PR y
`main` recibió la `v0.3.0` y ya solo recibirá la release final (`v1.0.0`). Cada PR la aprueba al menos otra persona y
debe pasar el CI. Los cambios en `.github/`, `pom.xml`, `DECISIONS.md` y este fichero los aprueban el
coordinador o el secretario.
