# syntax=docker/dockerfile:1
#
# Receta para construir la imagen de cualquiera de los servicios. Es la misma para todos; el
# argumento MODULO dice cuál se construye. Se usa desde compose.yaml:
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

# ---------- Etapa 2: ejecutar ----------
# Imagen "distroless": solo trae Java, sin terminal ni gestor de paquetes. La variante "nonroot"
# ejecuta el programa con un usuario sin privilegios.
FROM gcr.io/distroless/java25-debian13:nonroot
WORKDIR /app
COPY --from=compilacion /capas/dependencies/ ./
COPY --from=compilacion /capas/spring-boot-loader/ ./
COPY --from=compilacion /capas/snapshot-dependencies/ ./
COPY --from=compilacion /capas/application/ ./

# MaxRAMPercentage: Java usa como mucho el 75 % de la memoria que se le dé al contenedor.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
