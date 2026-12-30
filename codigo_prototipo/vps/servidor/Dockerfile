# Servidor simulado del VPS. Construcción en dos etapas: la imagen final no lleva JDK ni Gradle.
FROM docker.io/library/gradle:8.14-jdk21 AS construccion
WORKDIR /fuente
COPY settings.gradle.kts build.gradle.kts ./
COPY gradle ./gradle
COPY src ./src
RUN gradle installDist --no-daemon -q

FROM docker.io/library/eclipse-temurin:21-jre
# Usuario sin privilegios; el servidor no necesita escribir fuera de /secretos.
RUN useradd --system --uid 10001 servidor && mkdir /secretos && chown servidor /secretos
COPY --from=construccion /fuente/build/install/servidor-simulado /app
USER servidor
EXPOSE 8080
ENV PUERTO=8080 RUTA_CLAVE_JWK=/secretos/clave-firma.jwk
ENTRYPOINT ["/app/bin/servidor-simulado"]
