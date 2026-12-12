# syntax=docker/dockerfile:1

# ---- Build stage ----
FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /workspace

# Use the Maven distribution already installed in this pinned build image.
# This avoids a second network download through the Maven Wrapper during Docker builds.
COPY pom.xml .

RUN --mount=type=cache,target=/root/.m2 \
    for attempt in 1 2 3; do \
      mvn -B -q dependency:go-offline > /tmp/maven-dependency.log 2>&1; status=$?; \
      cat /tmp/maven-dependency.log; \
      if [ "$status" -eq 0 ]; then exit 0; fi; \
      if ! grep -Eqi 'status code: 429|Too Many Requests' /tmp/maven-dependency.log; then exit "$status"; fi; \
      if [ "$attempt" -eq 3 ]; then exit "$status"; fi; \
      sleep "$((attempt * 20))"; \
    done

COPY src ./src
RUN --mount=type=cache,target=/root/.m2 \
    for attempt in 1 2 3; do \
      mvn -B -q clean package -DskipTests > /tmp/maven-package.log 2>&1; status=$?; \
      cat /tmp/maven-package.log; \
      if [ "$status" -eq 0 ]; then exit 0; fi; \
      if ! grep -Eqi 'status code: 429|Too Many Requests' /tmp/maven-package.log; then exit "$status"; fi; \
      if [ "$attempt" -eq 3 ]; then exit "$status"; fi; \
      sleep "$((attempt * 20))"; \
    done

# ---- Runtime stage ----
FROM eclipse-temurin:21-jre
WORKDIR /app

# Run as an unprivileged user. The application keeps no files on disk.
RUN groupadd --system --gid 10001 ems \
    && useradd --system --uid 10001 --gid ems --home-dir /app ems \
    && chown -R ems:ems /app

COPY --from=build --chown=ems:ems /workspace/target/employee-management-system.jar /app/app.jar

USER ems
EXPOSE 8080

ENV SPRING_PROFILES_ACTIVE=prod \
    JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError -Duser.timezone=Africa/Nairobi"

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
