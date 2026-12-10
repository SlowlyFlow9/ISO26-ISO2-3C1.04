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

- El `pom.xml` raíz lleva la versión del proyecto (`0.N.0`, con N el número de iteración) y cada módulo
  (`servidor` y `cliente`) la suya.
- En `develop` las tres versiones llevan `-SNAPSHOT`. Las PR de casos de uso **no cambian las versiones**:
  suben una vez por iteración. El job `version-del-modulo` del CI avisa si no se cumple.
- **Release de iteración**, al cerrar cada iteración:
  1. Rama `release/0.N.0` desde `develop`.
  2. `mvn versions:set -DnewVersion=0.N.0 -DgenerateBackupPoms=false` en la raíz y quitar `-SNAPSHOT` a
     mano a las versiones de los dos módulos.
  3. PR a `main`, etiqueta `v0.N.0` sobre `main` y release de GitHub, indicando en la descripción las
     versiones de `servidor` y `cliente`.
  4. PR de vuelta a `develop`.
  5. En una rama `chore/` con su PR, `develop` pasa a `0.(N+1).0-SNAPSHOT` y cada módulo a su siguiente
     versión `-SNAPSHOT`.
- La entrega del 15/12/2026 es la `v1.0.0` y sigue el mismo procedimiento.
- Las etiquetas `v0.1.0` a `v0.12.0` (salvo `v0.3.0`, que pasó por `main`) están sobre `develop`: son marcas
  de iteración, no releases. No se ponen más etiquetas en `develop`.
- El procedimiento completo y la tabla de versiones están en
  [Gestión de configuración](https://github.com/SlowlyFlow9/ISO26-ISO2-3C1.04/wiki/Gestion-de-configuracion).

## Revisión y aprobación

- Toda PR necesita el CI en verde y la aprobación de **al menos otra persona del equipo**
  distinta de quien la escribió.
- Los cambios en `.github/`, en los `pom.xml`, en `DECISIONS.md` y en `CLAUDE.md` los aprueba el
  coordinador (Fernando Izquierdo) o el secretario (Carlos López), según [CODEOWNERS](.github/CODEOWNERS).
- Cada PR indica en su descripción si se ha usado IA y qué ha hecho (plantilla de PR).
- Los commits se hacen con la cuenta de la universidad.
