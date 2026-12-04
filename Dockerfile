# OPS-002 — containerized, reproducible TribunalTrack image.
#
# The default target runs the Spring Boot server. Build with --target full to
# include the JavaFX client and a browser viewer for the desktop.
#
# No secrets are baked into the image or its build arguments. All runtime
# configuration (database credentials, JWT keys, PII_ENCRYPTION_KEY, ...) is
# supplied externally at `docker run` time (see docs/DEPLOYMENT.md).
#
# Base images are pinned to explicit Eclipse Temurin 17.0.16+8 tags (not `latest`).

# syntax=docker/dockerfile:1

# ---------- Build stage ----------
FROM eclipse-temurin:17.0.16_8-jdk-jammy AS build

WORKDIR /workspace

# Copy the Gradle wrapper and build descriptors first so dependency resolution is
# cacheable independently of source changes.
COPY gradlew ./
COPY gradle ./gradle
COPY settings.gradle build.gradle ./
RUN chmod +x ./gradlew

# Warm the dependency cache (best-effort; resolution of the build/test classpath).
RUN ./gradlew --no-daemon --console=plain dependencies --configuration runtimeClasspath > /dev/null 2>&1 || true

# Build the executable boot jar. Tests are executed by CI (OPS-001), not by this
# packaging stage; test sources are intentionally not copied into the build context.
COPY src/main ./src/main
RUN ./gradlew --no-daemon --console=plain bootJar -x test \
 && find build/libs -maxdepth 1 -name '*.jar' ! -name '*-plain.jar' -exec cp {} /workspace/app.jar \;

# ---------- Runtime stage ----------
FROM eclipse-temurin:17.0.16_8-jre-jammy AS backend

# Unprivileged, non-root runtime user.
RUN groupadd --system --gid 10001 tribunaltrack \
 && useradd --system --uid 10001 --gid tribunaltrack --home-dir /app --shell /usr/sbin/nologin tribunaltrack

WORKDIR /app

# Application artifact (owned by the runtime user).
COPY --from=build --chown=10001:10001 /workspace/app.jar /app/app.jar

# Default filesystem document-storage root (used only when DOCUMENT_STORAGE_TYPE=filesystem).
RUN mkdir -p /app/data/documents && chown -R tribunaltrack:tribunaltrack /app/data

USER 10001:10001

EXPOSE 8080
# JVM options may be supplied at runtime, e.g. -e JAVA_OPTS="-Xmx512m".
ENV JAVA_OPTS=""

# exec ensures the JVM receives signals (clean SIGTERM shutdown).
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]

# JavaFX dependencies are selected for the target Linux architecture by Gradle.
FROM build AS desktop-build
WORKDIR /desktop
COPY frontend/gradlew frontend/build.gradle frontend/settings.gradle ./
COPY frontend/gradle ./gradle
COPY frontend/src/main ./src/main
RUN chmod +x gradlew && ./gradlew --no-daemon --console=plain installDist

FROM eclipse-temurin:17.0.16_8-jre-noble AS full
WORKDIR /app
# JavaFX for Linux ARM64 requires glibc 2.38 or newer.
RUN groupadd --system --gid 10001 tribunaltrack \
 && useradd --system --uid 10001 --gid tribunaltrack --home-dir /app --shell /usr/sbin/nologin tribunaltrack \
 && apt-get update \
 && apt-get install -y --no-install-recommends \
      fonts-dejavu-core libgtk-3-0t64 novnc openbox openssl websockify x11-utils x11vnc xvfb \
 && rm -rf /var/lib/apt/lists/* \
 && mkdir -p /app/data/documents /app/shared /tmp/.X11-unix \
 && chmod 1777 /tmp/.X11-unix \
 && chown -R 10001:10001 /app
COPY --from=build --chown=10001:10001 /workspace/app.jar /app/app.jar
COPY --from=desktop-build /desktop/build/install/tribunaltrack /opt/tribunaltrack-desktop
COPY --chmod=755 scripts/docker-entrypoint.sh /usr/local/bin/tribunaltrack-container
USER 10001:10001
EXPOSE 8080 6080
ENTRYPOINT ["/usr/local/bin/tribunaltrack-container"]
CMD ["backend"]

# Keep the server image small for hosted deployments such as Render.
FROM backend AS runtime
