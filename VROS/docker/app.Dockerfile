# syntax=docker/dockerfile:1.7

# One multi-stage Dockerfile builds every Spring Boot module. Compose passes the Maven
# artifact id as MODULE so the same recipe produces vros-app, the worker and both services.
FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace

ARG MODULE
RUN test -n "$MODULE"

COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
COPY vros-contracts/pom.xml vros-contracts/pom.xml
COPY vros-domain/pom.xml vros-domain/pom.xml
COPY vros-application/pom.xml vros-application/pom.xml
COPY vros-infrastructure/pom.xml vros-infrastructure/pom.xml
COPY vros-app/pom.xml vros-app/pom.xml
COPY optimization-worker/pom.xml optimization-worker/pom.xml
COPY vros-distance-service/pom.xml vros-distance-service/pom.xml
COPY vros-delivery-request-service/pom.xml vros-delivery-request-service/pom.xml

COPY vros-contracts/src vros-contracts/src
COPY vros-domain/src vros-domain/src
COPY vros-application/src vros-application/src
COPY vros-infrastructure/src vros-infrastructure/src
COPY vros-app/src vros-app/src
COPY optimization-worker/src optimization-worker/src
COPY vros-distance-service/src vros-distance-service/src
COPY vros-delivery-request-service/src vros-delivery-request-service/src

RUN --mount=type=cache,target=/root/.m2 \
    ./mvnw -B -DskipTests -pl "${MODULE}" -am package

FROM eclipse-temurin:21-jre
WORKDIR /app

ARG MODULE
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && useradd --system --uid 1001 --home-dir /app app \
    && mkdir -p /app/data \
    && chown -R app:app /app

COPY --from=build "/workspace/${MODULE}/target/${MODULE}-0.0.1-SNAPSHOT.jar" /app/app.jar

USER app
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/app.jar"]
