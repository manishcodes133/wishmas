# Wishmas backend: production image.
#   docker build -t wishmas-backend:<version> backend/
# Build stage compiles with the Maven wrapper (tests run in CI, not in the image build).
FROM eclipse-temurin:25-jdk-alpine AS build
WORKDIR /workspace
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -q -B dependency:go-offline
COPY src/ src/
RUN ./mvnw -q -B -DskipTests package \
    && mkdir -p target/extracted \
    && java -Djarmode=tools -jar target/*.jar extract --layers --launcher --destination target/extracted

# Runtime: JRE only, non-root, read-only friendly (writes only to the uploads volume and /tmp).
FROM eclipse-temurin:25-jre-alpine
RUN addgroup -S wishmas && adduser -S -G wishmas -H -s /sbin/nologin wishmas \
    && mkdir -p /var/lib/wishmas/uploads && chown wishmas:wishmas /var/lib/wishmas/uploads \
    && apk add --no-cache curl
WORKDIR /app
COPY --from=build /workspace/target/extracted/dependencies/ ./
COPY --from=build /workspace/target/extracted/spring-boot-loader/ ./
COPY --from=build /workspace/target/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/target/extracted/application/ ./
USER wishmas
ENV SPRING_PROFILES_ACTIVE=prod \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError -Djava.security.egd=file:/dev/./urandom"
EXPOSE 8081 8082
# Liveness on the private management port (8082); readiness is checked by the orchestrator/compose.
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
    CMD curl -fsS http://127.0.0.1:${MANAGEMENT_PORT:-8082}/actuator/health/liveness || exit 1
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
