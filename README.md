# Laboratorio: WARs Java EE *legacy* en WildFly 26.1 + Oracle en Docker, desplegados con Maven

> 🇬🇧 **English summary below** · 🇸🇻 Versión completa en español más abajo.

## English summary

**What this is:** a personal lab where I brought a set of **legacy Java EE applications** (two Spring 5
REST APIs + two JSF/PrimeFaces frontends) back to life on a laptop, **without their source code**:
only the compiled `.war` files and the database scripts.

**Stack:** WildFly 26.1 · JDK 21 · Oracle Free 23 in Docker · Maven + `wildfly-maven-plugin` · Quarkus mocks · WSL2.

**What I did**
- Provisioned the Oracle driver and JNDI datasources **as code** (Maven + JBoss CLI). No hand-editing of `standalone.xml`, and no secrets in the repo.
- Deployed four WARs one at a time, and diagnosed each failure from the server logs.
- Replaced two **external services that only exist inside the institution's network** (a national ID
  registry and a corporate login) with **Quarkus mocks that speak the same JSON contract**. I didn't patch the binaries; the frontends never notice that they are talking to a mock.

**Engineering lessons** (detailed in Spanish below)
1. `javax` vs `jakarta`: this is why it runs on WildFly 26.1 and not 27+.
2. A Hibernate version bundled inside the WAR vs the one the server provides, and `hbm2ddl=validate` as a schema check.
3. Identity columns + seed rows with explicit ids cause `ORA-00001`. The fix is to resync the sequence.
4. Authorization rules are cached at startup, so you have to redeploy after changing them (that's how I got a redirect loop).
5. Hard-coded absolute paths, and hand-exported SQL scripts that needed normalizing.

**Deliberately excluded:** the third-party application artifacts (WARs, SQL, classes), which contain
personal data, and the security findings, which were reported privately to the system's owner.

| Folder | Contents |
|---|---|
| `mocks/rnpn-mock` | ID-registry mock (Quarkus) |
| `mocks/loginmag-mock` | Corporate-login mock (Quarkus) |
| `deploy/` | `pom.xml`, `wildfly.sh`, `datasources.cli` (placeholders, no secrets) |

---


Laboratorio personal, armado en una tarde, para **levantar y entender un conjunto de aplicaciones
Java heredadas** (dos APIs REST con Spring 5 + dos frontends JSF/PrimeFaces) sin tener el código
fuente: solo los `.war` compilados y los scripts de base de datos.

El objetivo no fue el sistema en sí, sino practicar el **oficio de despliegue**: servidor de
aplicaciones, datasources, `persistence.xml`, orden de arranque, y cómo **sustituir servicios
externos por mocks** para poder correr todo en una laptop.

> Los artefactos de la aplicación real (WARs, scripts SQL, clases) **no están en este repo**: son
> de un tercero y contienen datos personales. Aquí va solo mi andamiaje (mocks, scripts de
> despliegue) y la bitácora de lo aprendido.

## Stack

| Pieza | Versión |
|---|---|
| Servidor de aplicaciones | WildFly 26.1.3.Final (la última con espacio de nombres `javax`, no `jakarta`) |
| JDK | Temurin 21 (vía SDKMAN) |
| Base de datos | Oracle Free 23 en Docker (`gvenzl/oracle-free`) |
| Build / despliegue | Apache Maven 3.9 + `wildfly-maven-plugin` |
| Mocks de servicios externos | Quarkus 3.40 (`rest-jackson`) |
| Entorno | Ubuntu en WSL2 |

## Arquitectura del laboratorio

```
frontend JSF (admin)    ─┐                           ┌─> API 1 ─┐
frontend JSF (market)   ─┼─ REST + JWT ──────────────┤          ├─> Oracle (Docker)
                         │                            └─> API 2 ─┘
                         ├─ mock "registro civil"  (Quarkus :8081)
                         └─ mock "login corporativo" (Quarkus :8082)
```

Las dos APIs guardan en Oracle vía JNDI (`java:/ds1`, `java:/ds2`). Los dos frontends no tocan la
base: todo lo piden por REST. Para autenticar usuarios, los frontends dependían de **dos servicios
externos que no existen fuera de la red institucional**; ahí entran los mocks.

## Pasos

1. **Oracle Free en Docker** (puerto 1521, servicio `FREEPDB1`), con un volumen para no perder los
   datos al reiniciar el contenedor.
2. **WildFly 26.1** descomprimido; arranca con `wildfly.sh start` (puertos 8080 / consola 9990).
3. **Driver y datasources por Maven**: `wildfly-maven-plugin` baja `ojdbc11` de Maven Central y
   ejecuta un script CLI (`datasources.cli`) contra el servidor. Nada de editar `standalone.xml` a
   mano. Las contraseñas salen de un `.oracle.env` que **no se versiona**.
4. **Despliegue de los WAR** con `mvn wildfly:execute-commands@desplegar-*`, de uno en uno, leyendo
   el log en cada paso.
5. **Mocks en Quarkus** para los servicios externos (ver abajo).

## El patrón clave: mockear la dependencia externa, no parchear el WAR

Los frontends resolvían identidad contra servicios de la red del MAG (un registro de personas por
DUI y un login corporativo de empleados). En vez de modificar el código compilado, levanté **mocks
que hablan el mismo contrato**:

- **`rnpn-mock`** (`/mocks/rnpn-mock`): responde a la consulta de persona por documento con personas
  **ficticias**, en el mismo JSON que el frontend espera.
- **`loginmag-mock`** (`/mocks/loginmag-mock`): autentica a un empleado ficticio y entrega sus
  permisos. Reusa las **clases DTO reales** del frontend como dependencia, de modo que el JSON calza
  exacto al deserializar — sin adivinar nombres de campo.

Luego apunté la URL de cada servicio (en la configuración del WAR, en una copia) a `localhost:8081`
y `localhost:8082`. El frontend nunca se entera de que habla con un mock.

## Bitácora: lo que se aprende peleando con un sistema heredado

Estas son observaciones de ingeniería, útiles para cualquier migración de apps Java EE viejas:

1. **`javax` vs `jakarta`.** El código usa `javax.*` (Java EE 7/8). Por eso WildFly **26.1** y no
   27+: a partir de la 27 el espacio de nombres es `jakarta` y estos WAR ni cargan.
2. **Hibernate embebido vs el del servidor.** Los WAR traían Hibernate viejo adentro; WildFly usa el
   suyo (5.3). El `persistence.xml` con `hbm2ddl.auto=validate` sirvió para confirmar que el esquema
   de la base calza con las entidades.
3. **`GENERATED BY DEFAULT AS IDENTITY` + inserciones con id explícito = colisión.** Si siembras
   filas con `id` fijo, el contador de identidad no avanza y la siguiente inserción de la app choca
   con `ORA-00001`. Hay que resincronizar el contador al `MAX(id)+1`.
4. **Autorización cargada una sola vez al arrancar.** El frontend admin pide sus reglas de permiso
   al login corporativo **en el arranque**, no en cada petición. Cambiar la respuesta del mock exige
   **redesplegar** para que las relea. Olvidarlo costó un `ERR_TOO_MANY_REDIRECTS` (la regla tapaba
   hasta la propia página de login).
5. **Rutas absolutas incrustadas.** El código escribe logs en rutas fijas del servidor original
   (`/home/usuario/content/...`). En otra máquina truena hasta que creas esas carpetas.
6. **Scripts SQL exportados a mano fallan.** Varios `INSERT`/`UPDATE` venían sin `;`, con espacios
   no separables (U+00A0) y en orden incorrecto (una vista usaba una columna que el mismo script
   agregaba después). Un script de carga idempotente los normaliza sin tocar los originales.

## Qué quedó fuera a propósito

- **JasperReports** (PDF de reportes): sin servidor Jasper, esas pantallas fallan. No era el foco.
- **Observaciones de seguridad**: se encontraron durante el laboratorio y se reportan **por canal
  privado** a quien administra el sistema, no aquí.

## Estructura del repo

```
mocks/rnpn-mock/        # mock del registro de personas (Quarkus)
mocks/loginmag-mock/    # mock del login corporativo (Quarkus)
deploy/                 # pom.xml, wildfly.sh y datasources.cli (con marcadores, sin secretos)
```
