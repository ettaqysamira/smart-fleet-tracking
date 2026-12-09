# syntax=docker/dockerfile:1
# Multi-stage build : image Java 21 (JRE) sans Maven à l'exécution

FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /workspace

COPY pom.xml ./
COPY services/pom.xml ./services/pom.xml
COPY services/tracking-service/pom.xml ./services/tracking-service/pom.xml

RUN mvn -q -B -f services/tracking-service/pom.xml dependency:go-offline

COPY services/tracking-service/src ./services/tracking-service/src
RUN mvn -q -B -f services/tracking-service/pom.xml package spring-boot:repackage -Dmaven.test.skip=true

FROM eclipse-temurin:21-jre
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/*

WORKDIR /app
COPY --from=build /workspace/services/tracking-service/target/*.jar app.jar

EXPOSE 8083
HEALTHCHECK --interval=30s --timeout=10s --start-period=120s --retries=3 \
  CMD curl -fsS http://localhost:8083/actuator/health || exit 1

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
