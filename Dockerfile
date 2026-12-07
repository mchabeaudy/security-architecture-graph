# Construction : Gradle construit le front Vue (Node téléchargé par le plugin) puis le jar Spring Boot qui l'embarque.
FROM eclipse-temurin:25-jdk AS build
WORKDIR /src
COPY gradlew settings.gradle build.gradle ./
COPY gradle gradle
RUN ./gradlew --version --no-daemon > /dev/null
COPY frontend/package.json frontend/package-lock.json frontend/build.gradle frontend/
COPY backend/build.gradle backend/
RUN ./gradlew :frontend:npmInstall --no-daemon
COPY frontend frontend
COPY backend/src backend/src
# Les tests tournent avec `./gradlew build` en local, pas pendant la construction de l'image.
RUN ./gradlew :backend:bootJar -x test --no-daemon

FROM eclipse-temurin:25-jre-alpine
RUN addgroup -g 10001 -S app && adduser -u 10001 -S -G app -H app \
    && mkdir -p /data && chown app:app /data
WORKDIR /app
COPY --from=build --chown=app:app /src/backend/build/libs/app.jar app.jar
ENV SAG_BIND_ADDRESS=0.0.0.0 \
    SAG_PORT=8090 \
    SAG_DATA_DIR=/data \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
USER 10001:10001
VOLUME /data
EXPOSE 8090
HEALTHCHECK --interval=10s --timeout=3s --start-period=30s --retries=5 \
    CMD wget -q -O /dev/null http://127.0.0.1:8090/actuator/health || exit 1
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
