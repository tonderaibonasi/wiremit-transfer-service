FROM eclipse-temurin:21-jdk-jammy AS build

WORKDIR /workspace/backend
COPY backend/pom.xml backend/mvnw ./
COPY backend/.mvn .mvn
COPY backend/src src
COPY database /workspace/database
RUN chmod +x mvnw && ./mvnw --batch-mode --no-transfer-progress clean verify

FROM eclipse-temurin:21-jre-jammy AS runtime

RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --gid 10001 app \
    && useradd --uid 10001 --gid app --no-create-home --shell /usr/sbin/nologin app

WORKDIR /app
COPY --from=build --chown=app:app /workspace/backend/target/transfer-service-0.0.1-SNAPSHOT.jar app.jar
USER app

EXPOSE 8080
HEALTHCHECK --interval=10s --timeout=5s --start-period=30s --retries=5 \
    CMD curl --fail --silent --show-error http://localhost:8080/health || exit 1
ENTRYPOINT ["java", "-jar", "app.jar"]
