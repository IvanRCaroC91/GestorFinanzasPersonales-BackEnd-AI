# SmartKash Backend

Backend del Gestor de Finanzas Personales (TFM UNIR). Maven multimódulo con Java 25 y Spring Boot 4.1.

## Módulos
- `nucleo-financiero`: tipos compartidos sin framework (Dinero, TasaInteres, Periodo).
- `nucleo-web`: errores RFC 9457 e idempotencia.
- `eureka`: servidor de descubrimiento privado, donde los servicios se registran por su nombre.
- `svc-identidad`: registro, verificación del correo, inicio de sesión y tokens de acceso.
- `svc-finanzas`: cuentas, categorías, movimientos, presupuestos, metas e informes.
- `svc-asistente`: resumen del mes en lenguaje sencillo (con las cifras de `svc-finanzas`) y clasificación de movimientos con IA.

## Compilar
./mvnw verify

Las pruebas de integración arrancan PostgreSQL y Mailpit en Docker con Testcontainers, así que
necesitan Docker Desktop abierto. No hace falta ningún archivo `.env` ni ninguna clave: las
pruebas generan las suyas.

## Arranque rápido

Solo necesitas Docker Desktop abierto: los servicios se compilan y se ejecutan dentro de Docker.
Java (JDK 25, con `JAVA_HOME` apuntando a él) hace falta únicamente para programar o ejecutar las
pruebas. Todos los comandos se lanzan desde la raíz del repositorio.

**Solo la primera vez:**

1. Crea la clave de firma, fuera del repositorio (en Windows, desde Git Bash):
   `openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:3072 -out <ruta-fuera-del-repo>/firma.pem`
2. Copia `.env.ejemplo` como `.env` y cambia cada `cambiar-esto`. En
   `IDENTIDAD_CLAVE_FIRMA_RUTA` pon la ruta de la clave, con `/` también en Windows.

**Cada vez:** un solo comando levanta PostgreSQL, Mailpit, Eureka, identidad, finanzas y asistente.

    docker compose up -d

La primera vez tarda varios minutos, porque construye las imágenes. Después, cada servicio espera a
que estén listos los que necesita, y el comando termina cuando ha arrancado el último.

Para comprobarlo, ejecuta `docker compose ps`: Eureka, identidad, finanzas, asistente y PostgreSQL deben
aparecer como `healthy` (sanos). `starting` significa que aún arrancan, y `unhealthy`, que no
responden o que no llegan a su base de datos; en ese caso mira sus mensajes con
`docker compose logs -f svc-identidad` (o `svc-finanzas`, `svc-asistente`). Para detenerlo todo:
`docker compose down`.

`docker compose up -d` usa las imágenes ya construidas. Si cambia el código (por ejemplo, tras un
`git pull`), reconstrúyelas con `docker compose up -d --build`.

Las secciones siguientes explican cada paso con detalle.

## Arranque local del servicio de identidad

> El archivo `compose.yaml` y la carpeta `infra/` son **solo para desarrollo local**. No sirven
> para desplegar: la base de datos queda en un contenedor de tu equipo, sin copias de seguridad
> ni cifrado de conexiones, y los correos no salen de tu equipo.

Necesitas Docker Desktop abierto y `JAVA_HOME` apuntando a un JDK 25.

1. **Crea la clave de firma de los tokens**, fuera de la carpeta del repositorio. Es una clave
   privada RSA de 3072 bits en formato PEM (PKCS#8). En Windows, `openssl` viene con Git: ábrelo
   desde Git Bash.

       openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:3072 -out <ruta-fuera-del-repo>/firma.pem

   Es un secreto: no la compartas ni la copies dentro del repositorio (los archivos `.pem` y
   `.key` están en `.gitignore` por si acaso). Si se pierde, basta con crear otra; las sesiones
   abiertas dejarán de valer.

2. **Prepara las variables.** Copia `.env.ejemplo` como `.env` y rellena cada valor; el archivo
   explica cada uno. El archivo `.env` no se sube al repositorio. Las del servicio de identidad:

   | Variable | Para qué |
   |---|---|
   | `IDENTIDAD_BD_*` | Conexión a la base de datos y usuarios. |
   | `IDENTIDAD_CLAVE_FIRMA_RUTA` | Ruta del archivo `firma.pem` del paso 1. |
   | `IDENTIDAD_PUERTO` | Puerto del servicio. Por defecto `8081`; el `8080` queda para el gateway. |
   | `IDENTIDAD_TOKEN_EMISOR` | Quién emite los tokens (`iss`), por ejemplo `http://localhost:8081`. |
   | `IDENTIDAD_SMTP_HOST`, `IDENTIDAD_SMTP_PUERTO` | Servidor de correo: el Mailpit local (`127.0.0.1`, `1025`). |
   | `IDENTIDAD_CORREO_REMITENTE` | Dirección que aparece como remitente. |
   | `IDENTIDAD_ENLACE_BASE` | Dirección de la web a la que apunta el enlace de verificación. |
   | `EUREKA_USUARIO`, `EUREKA_CONTRASENA` | Credenciales del servidor de descubrimiento. Las usan Eureka y los servicios que se registran en él. |

   Si falta alguna, el servicio no arranca y el error dice cuál. Las credenciales de Eureka
   viven solo en tu `.env`: nunca se escriben en el repositorio.

   Eureka y los servicios leen el `.env` por sí mismos con el formato `.properties`, así que:
   - Escribe las rutas con `/` también en Windows (`C:/claves/firma.pem`): la barra `\` es un
     carácter especial en ese formato y se perdería.
   - No pongas comillas alrededor de los valores: formarían parte del valor.
   - Una variable definida en el sistema o en la terminal manda sobre la del `.env`.

3. **Levanta los contenedores** (PostgreSQL 18, Mailpit, Eureka, identidad, finanzas y asistente): `docker compose up -d`
   La primera vez se crean las bases `identidad`, `finanzas` y `asistente`, cada una con sus dos usuarios: el
   que crea las tablas y el que usa el servicio, que solo puede leer y escribir datos. También se
   construyen las imágenes de Eureka y de los tres servicios, que tarda más porque descarga las librerías.
   Si la descarga falla por un corte de red, repite el comando.

4. **Eureka** queda escuchando en el puerto `8761`, accesible solo desde tu equipo. Sus rutas
   piden el usuario y la contraseña de tu `.env` (salvo las de salud), y su panel web está desactivado. Es opcional:
   identidad arranca igualmente sin él y reintenta el registro en segundo plano.

   Si cambias su código, reconstruye la imagen: `docker compose up -d --build eureka`. Para
   arrancarlo con Maven en lugar de con Docker, para antes el contenedor, porque usan el mismo
   puerto:

       docker compose stop eureka
       ./mvnw -pl eureka spring-boot:run

5. **Identidad** queda escuchando en `http://localhost:8081`, accesible solo desde tu equipo. Recibe
   la clave de firma como un archivo de solo lectura; nunca se copia a la imagen. En Linux, el
   servicio se ejecuta con un usuario sin privilegios (número 65532) que debe poder leer ese
   archivo.

   Para reconstruirlo tras cambiar el código: `docker compose up -d --build svc-identidad`.

   **Mientras programas** es más cómodo arrancarlo con Maven, sin construir la imagen. Para antes el
   contenedor, porque usan el mismo puerto:

       docker compose stop svc-identidad
       ./mvnw -pl svc-identidad spring-boot:run

   Maven necesita las librerías compartidas en tu equipo: ejecuta `./mvnw install -DskipTests` la
   primera vez y cada vez que cambien `nucleo-financiero` o `nucleo-web`. Si el puerto está ocupado,
   termina con el error `Port 8081 was already in use`.

   Para comprobar que identidad aparece registrada (puede tardar unos segundos tras arrancar,
   a veces hasta un minuto), pide su ficha a Eureka. Escribe solo el usuario: `curl` pedirá la contraseña sin mostrarla
   ni dejarla en el historial. En PowerShell escribe `curl.exe` en lugar de `curl`.

       curl -u <usuario-de-eureka> -H "Accept: application/json" http://127.0.0.1:8761/eureka/apps/SVC-IDENTIDAD

   Si está registrada, la respuesta incluye `"status": "UP"`. Un 404 significa que aún no se ha
   registrado; un 401, que las credenciales no coinciden.

6. **Mira los correos** en `http://localhost:8025`. Mailpit es un buzón de pruebas: acepta todos
   los correos que envía el servicio y no entrega ninguno. Ahí aparece el correo de verificación
   con su enlace. Al parar el contenedor, los correos se pierden.

7. **Prueba con Postman** importando las colecciones de `infra/postman/`:
   - `registro-usuario.postman_collection.json`: el registro y sus errores.
   - `inicio-de-sesion.postman_collection.json`: el recorrido completo. Registra una cuenta, lee
     el enlace en Mailpit, inicia sesión, pide otro enlace, verifica, consulta las claves públicas
     y comprueba el bloqueo. Se puede ejecutar entera con el Runner de Postman. Su descripción
     explica dos avisos: bloquea la cuenta de prueba un minuto al final, y cada ejecución cuenta
     7 fallos desde tu IP (con 20 en 15 minutos la IP queda bloqueada).

   La cookie de renovación lleva el atributo `Secure`, que normalmente exige HTTPS. Los navegadores
   y Postman la aceptan igualmente en `http://localhost`.

Para parar los contenedores: `docker compose down`. Para borrar la base de datos y empezar de
cero (por ejemplo, si cambias las contraseñas de `.env`): `docker compose down -v`.

## Arranque local del servicio de finanzas

`docker compose up -d` también lo arranca, con las variables `FINANZAS_*` y `EUREKA_*` del mismo
`.env`. Queda escuchando en `http://localhost:8082`, accesible solo desde tu equipo. Para usar sus
rutas, identidad también debe estar arrancado: emite los tokens de acceso y publica las claves con
las que finanzas los comprueba.

Para reconstruirlo tras cambiar el código: `docker compose up -d --build svc-finanzas`.

**Mientras programas**, arráncalo con Maven (con las librerías compartidas ya instaladas, como se
explica en identidad). Para antes el contenedor, porque usan el mismo puerto:

    docker compose stop svc-finanzas
    ./mvnw -pl svc-finanzas spring-boot:run

Para las sugerencias de categoría con IA, `svc-finanzas` llama a `svc-asistente` en `FINANZAS_ASISTENTE_URL` (si el asistente está apagado o tarda, finanzas sigue respondiendo con la regla del comercio o `NINGUNA`). Si el asistente usa Ollama, sube `FINANZAS_ASISTENTE_TIEMPO_LECTURA=65s` en tu `.env`.

## Arranque local del servicio de asistente

`docker compose up -d` también lo arranca, con las variables `ASISTENTE_*` y `EUREKA_*` del mismo
`.env`. Queda escuchando en `http://localhost:8084`, accesible solo desde tu equipo. Usa su propia
base de datos (`asistente`) para controlar la cuota diaria de IA; para el resumen pide las cifras a
finanzas, que también debe estar arrancado (si finanzas no responde, el resumen contesta 503).

| Ruta | Acceso | Qué hace |
|---|---|---|
| `POST /api/v1/asistente/resumenes` | Token de acceso | Genera el resumen del mes. |
| `POST /interno/clasificar` | Token de acceso | Clasifica un movimiento entre categorías candidatas (uso interno desde finanzas). |

Tanto el resumen (403 si falta) como la clasificación (origen `NINGUNA` si falta) exigen el
consentimiento de uso de IA, que por defecto está denegado. Para probarlo, pon
`SMARTKASH_IA_CONSENTIMIENTO=concedido` en el `.env`.

Para reconstruirlo tras cambiar el código: `docker compose up -d --build svc-asistente`.

**Mientras programas**, arráncalo con Maven (con las librerías compartidas ya instaladas, como se
explica en identidad). Para antes el contenedor, porque usan el mismo puerto:

    docker compose stop svc-asistente
    ./mvnw -pl svc-asistente spring-boot:run

**Para usar un modelo local con Ollama**, en Docker pon `ASISTENTE_PERFIL=ollama` (y
`FINANZAS_ASISTENTE_TIEMPO_LECTURA=65s`) en el `.env`; con Maven, añade
`-Dspring-boot.run.profiles=ollama` al final del comando.

## Puertos en local

Cada pieza tiene su propio puerto para poder arrancarlas todas a la vez sin que choquen.

| Pieza | Puerto |
|---|---|
| gateway (aún no existe) | `8080` |
| `svc-identidad` | `8081` (variable `IDENTIDAD_PUERTO`) |
| `svc-finanzas` | `8082` (variable `FINANZAS_PUERTO`) |
| `svc-asistente` | `8084` (variable `ASISTENTE_PUERTO`) |
| `eureka` | `8761` |
| PostgreSQL del contenedor | `5433` (variable `POSTGRES_PUERTO_LOCAL`) |
| Mailpit: SMTP y página web | `1025` y `8025` |
| Frontend (Vite) | `5173` |

## Salud de los servicios

Eureka, identidad, finanzas y asistente tienen dos rutas para saber cómo están. Docker las consulta sin
credenciales, y solo responden el estado (`{"status":"UP"}`):

| Ruta | Qué indica |
|---|---|
| `GET /actuator/health/liveness` | El servicio está vivo. |
| `GET /actuator/health/readiness` | Puede atender peticiones. En identidad, finanzas y asistente incluye la base de datos. |

Las demás rutas de supervisión están cerradas.

## Rutas del servicio de identidad

| Ruta | Acceso | Qué hace |
|---|---|---|
| `POST /api/v1/auth/registro` | Pública | Crea la cuenta y envía el enlace de verificación. |
| `POST /api/v1/auth/inicio-sesion` | Pública | Devuelve el token de acceso (15 min) y pone la cookie de renovación (7 días). |
| `POST /api/v1/auth/verificacion-correo` | Pública | Verifica el correo con el token del enlace. |
| `POST /api/v1/auth/verificacion-correo/reenvio` | Token de acceso | Envía otro enlace (como mucho 3 por hora). |
| `GET /.well-known/jwks.json` | Pública | Claves públicas para comprobar los tokens. |

Cualquier otra ruta exige `Authorization: Bearer <token de acceso>`. Los errores siguen el formato
RFC 9457 (un estándar público para describir errores de una API web).