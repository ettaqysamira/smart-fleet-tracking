# syntax=docker/dockerfile:1
# Multi-stage build : image Java 21 (JRE) sans Maven à l'exécution

FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /workspace

# Copie des POMs (parent, services, module) pour la résolution Maven
COPY pom.xml ./
COPY services/pom.xml ./services/pom.xml
COPY services/discovery/pom.xml ./services/discovery/pom.xml

# Téléchargement des dépendances (couche mise en cache)
RUN mvn -q -B -f services/discovery/pom.xml dependency:go-offline

# Compilation du module
COPY services/discovery/src ./services/discovery/src
RUN mvn -q -B -f services/discovery/pom.xml package spring-boot:repackage -Dmaven.test.skip=true

FROM eclipse-temurin:21-jre
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/*

WORKDIR /app
COPY --from=build /workspace/services/discovery/target/*.jar app.jar

EXPOSE 8761
HEALTHCHECK --interval=30s --timeout=10s --start-period=120s --retries=3 \
  CMD curl -fsS http://localhost:8761/actuator/health || exit 1

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
