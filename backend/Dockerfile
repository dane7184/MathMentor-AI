# syntax=docker/dockerfile:1

FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace

# Resolve dependencies first so this layer is reused until the build files change.
COPY gradlew settings.gradle build.gradle ./
COPY gradle gradle
RUN chmod +x gradlew && ./gradlew --no-daemon dependencies > /dev/null

COPY src src
# Tests run in CI / locally (they need Docker for Testcontainers), not in the image build.
RUN ./gradlew --no-daemon bootJar -x test

FROM eclipse-temurin:21-jre
WORKDIR /app

# /data/images holds uploaded images (filesystem storage). Mount a volume there to keep them.
RUN useradd --system --no-create-home mathmentor     && mkdir -p /data/images && chown mathmentor /data/images
COPY --from=build /workspace/build/libs/*.jar app.jar

USER mathmentor
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
