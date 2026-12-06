# syntax=docker/dockerfile:1

# ---------- Stage 1: build ----------
FROM eclipse-temurin:25-jdk-alpine AS build
WORKDIR /workspace
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw
COPY src src
RUN --mount=type=cache,target=/root/.m2 \
    ./mvnw -B -q -DskipTests package && cp target/*.jar /workspace/app.jar

# ---------- Stage 2: run (JDK 21 + Python 3 for Live Interview Code Execution) ----------
FROM eclipse-temurin:25-jdk-alpine
RUN apk add --no-cache python3 \
    && addgroup -S app && adduser -S -G app app \
    && mkdir -p /app/uploads/resumes \
    && chown -R app:app /app
WORKDIR /app
COPY --from=build --chown=app:app /workspace/app.jar app.jar
USER app

ENV SERVER_PORT=8080 \
    SPRING_PROFILES_ACTIVE=prod \
    STORAGE_DIR=/app/uploads/resumes \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"

EXPOSE 8080

HEALTHCHECK --interval=15s --timeout=3s --start-period=40s --retries=5 \
  CMD wget -qO- http://127.0.0.1:8080/actuator/health | grep -q '"status":"UP"' || exit 1

ENTRYPOINT ["java", "-jar", "/app/app.jar"]