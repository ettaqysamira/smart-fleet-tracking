# syntax=docker/dockerfile:1
# Multi-stage build : image Java 21 (JRE) sans Maven à l'exécution

FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /workspace

COPY pom.xml ./
COPY services/pom.xml ./services/pom.xml
COPY services/mission-service/pom.xml ./services/mission-service/pom.xml

RUN mvn -q -B -f services/mission-service/pom.xml dependency:go-offline

COPY services/mission-service/src ./services/mission-service/src
RUN mvn -q -B -f services/mission-service/pom.xml package spring-boot:repackage -Dmaven.test.skip=true

FROM eclipse-temurin:21-jre
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/*

WORKDIR /app
COPY --from=build /workspace/services/mission-service/target/*.jar app.jar

EXPOSE 8084
HEALTHCHECK --interval=30s --timeout=10s --start-period=120s --retries=3 \
  CMD curl -fsS http://localhost:8084/actuator/health || exit 1

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
