# syntax=docker/dockerfile:1
# Multi-stage build : image Java 21 (JRE) sans Maven à l'exécution

FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /workspace

# Copie des POMs (parent, services, module) pour la résolution Maven
COPY pom.xml ./
COPY services/pom.xml ./services/pom.xml
COPY services/api-gateway/pom.xml ./services/api-gateway/pom.xml

# Téléchargement des dépendances (couche mise en cache)
RUN mvn -q -B -f services/api-gateway/pom.xml dependency:go-offline

# Compilation du module
COPY services/api-gateway/src ./services/api-gateway/src
RUN mvn -q -B -f services/api-gateway/pom.xml package spring-boot:repackage -Dmaven.test.skip=true

FROM eclipse-temurin:21-jre
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/*

WORKDIR /app
COPY --from=build /workspace/services/api-gateway/target/*.jar app.jar

EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=10s --start-period=120s --retries=3 \
  CMD curl -fsS http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
