# syntax=docker/dockerfile:1
#
# Receta para construir la imagen de cualquiera de los servicios. Es la misma para todos; el
# argumento MODULO dice cuál se construye y PUERTO, en qué puerto escucha. Se usa desde compose.yaml:
#
#   docker compose up -d --build eureka
#
# Tiene dos etapas. La primera compila y necesita Maven y el JDK. La segunda es la imagen final y
# solo lleva Java y el servicio: menos tamaño y menos programas que un atacante pueda aprovechar.

# ---------- Etapa 1: compilar ----------
FROM maven:3.9-eclipse-temurin-25 AS compilacion
ARG MODULO
WORKDIR /codigo
COPY . .

# Empaqueta el servicio y las librerías compartidas que usa. No ejecuta las pruebas: necesitan
# Docker y para eso está ./mvnw verify. La caché conserva las librerías descargadas, para no
# bajarlas otra vez en cada construcción.
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -q -pl "${MODULO:?Falta el argumento MODULO}" -am package -DskipTests

# Separa las librerías externas, que casi nunca cambian, del código propio. Así, al cambiar el
# código, Docker solo rehace la última capa de la imagen.
RUN cp "${MODULO}"/target/"${MODULO}"-*.jar app.jar \
    && java -Djarmode=tools -jar app.jar extract --layers --destination /capas

# Pequeño programa con el que Docker pregunta al servicio si está sano.
RUN javac -d /salud infra/docker/ComprobadorDeSalud.java

# ---------- Etapa 2: ejecutar ----------
# Imagen "distroless": solo trae Java, sin terminal ni gestor de paquetes. La variante "nonroot"
# ejecuta el programa con un usuario sin privilegios.
FROM gcr.io/distroless/java25-debian13:nonroot
ARG PUERTO
ENV SALUD_URL=http://127.0.0.1:${PUERTO}/actuator/health/readiness
WORKDIR /app
COPY --from=compilacion /salud/ /salud/
COPY --from=compilacion /capas/dependencies/ ./
COPY --from=compilacion /capas/spring-boot-loader/ ./
COPY --from=compilacion /capas/snapshot-dependencies/ ./
COPY --from=compilacion /capas/application/ ./

# Docker pregunta cada 30 segundos. Durante el arranque (hasta 2 minutos) pregunta cada 5 y los
# fallos no cuentan. Después, tres fallos seguidos marcan el contenedor como "unhealthy".
HEALTHCHECK --start-period=120s --start-interval=5s --interval=30s --timeout=10s --retries=3 \
    CMD ["java", "-Xmx32m", "-XX:TieredStopAtLevel=1", "-cp", "/salud", "ComprobadorDeSalud"]

# MaxRAMPercentage: Java usa como mucho el 75 % de la memoria que se le dé al contenedor.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
