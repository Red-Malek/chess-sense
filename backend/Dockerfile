# syntax=docker/dockerfile:1
# ---- build: compiles the Spring Boot jar. Tests run in CI (they need Docker for Testcontainers).
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B -q -DskipTests package && cp target/backend-*.jar /tmp/app.jar

# ---- runtime: JRE only, non-root user, no credentials baked in (all configuration via environment)
FROM eclipse-temurin:21-jre
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && useradd --system --uid 10001 --no-create-home chesssense
WORKDIR /app
COPY --from=build /tmp/app.jar /app/app.jar
USER chesssense
EXPOSE 5000
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75"
HEALTHCHECK --interval=15s --timeout=5s --start-period=90s --retries=5 \
    CMD curl -fsS http://localhost:5000/actuator/health || exit 1
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
