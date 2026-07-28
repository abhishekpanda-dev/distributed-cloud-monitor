FROM maven:3.9.11-eclipse-temurin-21-alpine AS build
WORKDIR /workspace

COPY pom.xml .
COPY monitoring-common/pom.xml monitoring-common/pom.xml
COPY monitoring-server/pom.xml monitoring-server/pom.xml
COPY monitoring-agent/pom.xml monitoring-agent/pom.xml
RUN mvn -B -pl monitoring-server -am dependency:go-offline

COPY monitoring-server/src monitoring-server/src
RUN mvn -B -pl monitoring-server -am package -DskipTests

FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S monitoring && adduser -S monitoring -G monitoring
WORKDIR /app
COPY --from=build --chown=monitoring:monitoring /workspace/monitoring-server/target/monitoring-server-*.jar app.jar
USER monitoring
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-Duser.timezone=UTC", "-jar", "/app/app.jar"]
