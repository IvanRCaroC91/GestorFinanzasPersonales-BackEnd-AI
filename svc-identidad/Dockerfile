# syntax=docker/dockerfile:1
#
# Imagen del servicio de identidad.
#
# Se construye desde la raiz del repositorio, porque el servicio necesita las librerias
# compartidas (nucleo-financiero y nucleo-web). Lo hace compose.yaml; a mano seria:
#   docker build -f svc-identidad/Dockerfile -t smartkash/svc-identidad:local .
#
# Tiene dos etapas (construccion "multietapa"):
#   1. compilacion: una imagen con el JDK 25 completo compila el servicio y prepara el jar.
#   2. ejecucion: una imagen Distroless con solo lo necesario para ejecutar Java 25. No lleva
#      consola, ni gestor de paquetes, ni compilador: menos piezas que un atacante pueda usar
#      y menos vulnerabilidades que parchear. De la primera etapa solo se copia el resultado.

# ---------------------------------------------------------------------------------------
# Etapa 1: compilacion
# ---------------------------------------------------------------------------------------
FROM eclipse-temurin:25-jdk AS compilacion
WORKDIR /fuente

# Maven necesita los pom de todos los modulos para entender el proyecto, aunque solo se
# compilen identidad y sus librerias. De finanzas y eureka basta con el pom.
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
COPY nucleo-financiero/ nucleo-financiero/
COPY nucleo-web/ nucleo-web/
COPY svc-identidad/ svc-identidad/
COPY svc-finanzas/pom.xml svc-finanzas/pom.xml
COPY eureka/pom.xml eureka/pom.xml

# En Windows, mvnw puede tener finales de linea de Windows, que Linux no sabe ejecutar. Se
# convierten aqui, dentro de la imagen, sin tocar el archivo del repositorio.
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw

# Compila sin pruebas: las pruebas se ejecutan con ./mvnw verify, no al construir la imagen.
# La "cache mount" guarda las dependencias descargadas entre construcciones, para no bajarlas
# todas cada vez.
RUN --mount=type=cache,target=/root/.m2 \
    ./mvnw -q -B -pl svc-identidad -am package -DskipTests

# Separa el jar en capas: librerias de terceros (cambian poco) y codigo propio (cambia mucho).
# Docker guarda cada capa por separado, asi que al cambiar el codigo solo se vuelve a copiar
# la capa pequena.
RUN JAR=$(find svc-identidad/target -maxdepth 1 -name 'svc-identidad-*.jar' ! -name '*.original' | head -n 1) \
    && java -Djarmode=tools -jar "$JAR" extract --layers --application-filename app.jar --destination /extraido

# Compila el comprobador de salud (ver infra/docker/ComprobarSalud.java).
COPY infra/docker/ComprobarSalud.java /salud/
RUN javac --release 25 -d /salud /salud/ComprobarSalud.java

# ---------------------------------------------------------------------------------------
# Etapa 2: ejecucion
# ---------------------------------------------------------------------------------------
# "nonroot": el programa corre con un usuario sin privilegios (UID 65532), nunca como root.
FROM gcr.io/distroless/java25-debian13:nonroot
WORKDIR /app

# Las capas, de la que menos cambia a la que mas.
COPY --from=compilacion /extraido/dependencies/ ./
COPY --from=compilacion /extraido/spring-boot-loader/ ./
COPY --from=compilacion /extraido/snapshot-dependencies/ ./
COPY --from=compilacion /extraido/application/ ./
COPY --from=compilacion /salud/ComprobarSalud.class /salud/

EXPOSE 8081

# Docker pregunta cada 15 segundos si el servicio esta sano. Le da 60 segundos para arrancar
# antes de empezar a contar fallos; tras 3 fallos seguidos lo marca como "unhealthy".
HEALTHCHECK --interval=15s --timeout=5s --start-period=60s --retries=3 \
    CMD ["/usr/bin/java", "-Xmx16m", "-cp", "/salud", "ComprobarSalud", "http://localhost:8081/actuator/health"]

# MaxRAMPercentage=75: Java usa como mucho el 75 % de la memoria que se le da al contenedor
# (mem_limit en compose.yaml) y deja el resto para lo que no es memoria de objetos.
ENTRYPOINT ["/usr/bin/java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
