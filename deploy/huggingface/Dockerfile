# Single-container image for the free public deployment on Hugging Face Spaces.
# The Space only holds this Dockerfile and its README: the source is cloned from GitHub at build time.
# nginx serves the React app on port 7860 and proxies /api to Spring Boot on localhost:8080.
# The database is external (Neon PostgreSQL with pgvector), configured through Space secrets.

# ---- source ----
FROM alpine/git:2.47.2 AS src
ARG REPO=https://github.com/dawood365365/CKD-Care.git
ARG REF=main
RUN git clone --depth 1 --branch "$REF" "$REPO" /src

# ---- frontend ----
FROM node:22-alpine AS web
WORKDIR /web
COPY --from=src /src/frontend/package.json /src/frontend/package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY --from=src /src/frontend/ ./
RUN npm run build

# ---- backend ----
FROM eclipse-temurin:21-jdk AS api
WORKDIR /build
COPY --from=src /src/backend/.mvn .mvn
COPY --from=src /src/backend/mvnw /src/backend/pom.xml ./
COPY --from=src /src/backend/src src
RUN chmod +x mvnw && ./mvnw -B -q package -DskipTests

# ---- runtime: Java 21 + nginx ----
FROM eclipse-temurin:21-jre
RUN apt-get update && apt-get install -y --no-install-recommends nginx \
    && rm -rf /var/lib/apt/lists/*
WORKDIR /app
COPY --from=api /build/target/ckd-care-backend-*.jar app.jar
COPY --from=web /web/dist /app/public
COPY --from=src /src/deploy/huggingface/nginx.conf /app/nginx.conf
COPY --from=src /src/deploy/huggingface/start.sh /app/start.sh
RUN chmod 755 /app/start.sh

# Spaces run the container as a non-root user: everything written at runtime goes to /tmp.
ENV CKD_MODEL_CACHE=/tmp/ckd/models \
    DJL_CACHE_DIR=/tmp/ckd/djl \
    HOME=/tmp \
    SESSION_COOKIE_SECURE=true
EXPOSE 7860
CMD ["/app/start.sh"]
