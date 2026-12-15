# syntax=docker/dockerfile:1.7

# One multi-stage Dockerfile builds every Spring Boot module. Compose passes the Maven
# artifact id as MODULE so the same recipe produces the gateway and every microservice.
FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace

ARG MODULE
RUN test -n "$MODULE"

COPY . .

RUN --mount=type=cache,target=/root/.m2 \
    ./mvnw -B -DskipTests -pl "services/${MODULE}" -am package

FROM eclipse-temurin:21-jre
WORKDIR /app

ARG MODULE
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && useradd --system --uid 1001 --home-dir /app app \
    && mkdir -p /app/data \
    && chown -R app:app /app

COPY --from=build "/workspace/services/${MODULE}/target/${MODULE}-0.0.1-SNAPSHOT.jar" /app/app.jar

USER app
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/app.jar"]
