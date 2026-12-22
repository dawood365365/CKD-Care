# syntax=docker/dockerfile:1
# ---- build ----
FROM eclipse-temurin:21-jdk AS build
WORKDIR /src
COPY .mvn .mvn
COPY mvnw pom.xml ./
COPY src src
# The Maven repository is kept in a BuildKit cache, so rebuilds don't download dependencies again.
RUN --mount=type=cache,target=/root/.m2 chmod +x mvnw && ./mvnw -B -q package -DskipTests

# ---- run ----
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --uid 1001 ckd && mkdir -p /app/cache && chown ckd /app/cache
# Local embedding model (ONNX) and tokenizer libraries are downloaded once into this cache (a volume in Compose).
ENV CKD_MODEL_CACHE=/app/cache/models DJL_CACHE_DIR=/app/cache/djl
COPY --from=build /src/target/ckd-care-backend-*.jar app.jar
USER ckd
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
