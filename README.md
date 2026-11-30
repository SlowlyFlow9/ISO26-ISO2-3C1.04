# ISO26-ISO2-3C1.04

Sistema Integral de Gestión de Radiodiagnóstico e Imagen Médica del SESCAM.
Proyecto de Ingeniería del Software II (UCLM, curso 2026/27), grupo 3C1.04.

La documentación (requisitos, planificación, actas, diseño e informes de pruebas) está en la
[wiki del repositorio](https://github.com/SlowlyFlow9/ISO26-ISO2-3C1.04/wiki). Las decisiones técnicas están en [DECISIONS.md](DECISIONS.md).

## Estructura

| Módulo | Contenido |
|---|---|
| `servidor` | Servicios, repositorios en memoria y rutas HTTP/JSON (JDK `HttpServer` y Gson) |
| `cliente` | Pantallas Swing, servicios HTTP del cliente y servicios simulados |

Los dos módulos cuelgan del `pom.xml` raíz (`radiodiagnostico`) y usan Java 21 y JUnit 5.

## Compilar y probar

```bash
mvn clean verify
```

Ejecuta los tests de los dos módulos y falla si la cobertura de líneas (JaCoCo) baja del 75 %.
Los informes quedan en `servidor/target/site/jacoco` y `cliente/target/site/jacoco`.

## Flujo de trabajo

- Git Flow: las ramas de trabajo salen de `develop` (`feature/CUxx-servidor`, `feature/CUxx-cliente`)
  y se fusionan en `develop` mediante PR. `main` solo recibe las releases.
- Cada caso de uso tiene una issue padre y dos hijas (servidor y cliente).
- Las decisiones se registran en [DECISIONS.md](DECISIONS.md) con el siguiente número libre.

## Versiones y releases

- Cada módulo tiene su **propia versión** en su `pom.xml` (`servidor` y `cliente`). Toda PR de un caso de
  uso que modifica el código de un módulo **sube el minor de la versión de ese módulo** (`0.4.0` pasa a
  `0.5.0`). La versión que queda al fusionar es la que se anota en la tabla de iteraciones de la wiki.
- El job `version-del-modulo` del CI avisa si una PR toca `src/main` de un módulo sin subir su versión.
  No bloquea el merge, y en una PR de solo documentación o tests termina sin error.
- El `pom.xml` raíz lleva la versión del proyecto, la de las releases (`v0.3.0`, `v0.14.0`, `v1.0.0`).
  Para una release se sube con `mvn versions:set -DnewVersion=X -DgenerateBackupPoms=false` en la raíz:
  actualiza el raíz y la referencia al padre en los módulos, y deja intactas las versiones de los módulos.

## Revisión y aprobación

- Toda PR necesita el CI en verde y la aprobación de **al menos otra persona del equipo**
  distinta de quien la escribió.
- Los cambios en `.github/`, en los `pom.xml`, en `DECISIONS.md` y en `CLAUDE.md` los aprueba el
  coordinador (Fernando Izquierdo) o el secretario (Carlos López), según [CODEOWNERS](.github/CODEOWNERS).
- Cada PR indica en su descripción si se ha usado IA y qué ha hecho (plantilla de PR).
- Los commits se hacen con la cuenta de la universidad.
