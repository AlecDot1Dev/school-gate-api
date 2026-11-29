# Multi-stage build: compile with the full JDK, then run on a smaller JRE-only image.

# --- Stage 1: build the jar ---
FROM eclipse-temurin:25-jdk AS build
WORKDIR /workspace

# Copy the build files first, so the dependency download is cached as its own layer
# and only re-runs when build.gradle changes, not on every code change.
COPY gradlew settings.gradle build.gradle ./
COPY gradle gradle
RUN chmod +x gradlew && ./gradlew --no-daemon dependencies > /dev/null

COPY src src
# Tests already ran in CI (they need Docker themselves), so skip them inside the image build.
RUN ./gradlew --no-daemon bootJar -x test

# --- Stage 2: run it ---
FROM eclipse-temurin:25-jre
WORKDIR /app

# Don't run as root inside the container.
RUN groupadd --system app && useradd --system --gid app app
COPY --from=build /workspace/build/libs/app.jar app.jar
USER app

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
