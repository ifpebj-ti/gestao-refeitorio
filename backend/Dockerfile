FROM maven:3.10.0-eclipse-temurin-27-alpine@sha256:54fd3b7b7032df11882c13099c99bbd39fccd65256221d5468fc3d04f6b7d949 AS build
WORKDIR /app
COPY pom.xml .
RUN --mount=type=cache,target=/root/.m2,sharing=locked \
    for delay in 0 30 60 120 240; do \
        if [ "$delay" -gt 0 ]; then \
            echo "Maven Central indisponível; nova tentativa em ${delay}s."; \
            sleep "$delay"; \
        fi; \
        if mvn -B -ntp dependency:go-offline; then exit 0; fi; \
    done; \
    exit 1
COPY src ./src
RUN --mount=type=cache,target=/root/.m2,sharing=locked \
    for delay in 0 30 60 120 240; do \
        if [ "$delay" -gt 0 ]; then \
            echo "Nova tentativa de build em ${delay}s."; \
            sleep "$delay"; \
        fi; \
        if mvn -B -ntp package -DskipTests; then exit 0; fi; \
    done; \
    exit 1

# Agente OpenTelemetry (#314): versão e checksum fixos; só é carregado se JAVA_TOOL_OPTIONS o ativar.
FROM maven:3.10.0-eclipse-temurin-27-alpine@sha256:54fd3b7b7032df11882c13099c99bbd39fccd65256221d5468fc3d04f6b7d949 AS otel-agent
ARG OTEL_AGENT_VERSION=2.33.1
ARG OTEL_AGENT_SHA256=e43a270df53c6f423e0ab157be9c27ccc01d5dc3232e162fe54777573db2f149
RUN wget -q -O /opentelemetry-javaagent.jar \
        "https://github.com/open-telemetry/opentelemetry-java-instrumentation/releases/download/v${OTEL_AGENT_VERSION}/opentelemetry-javaagent.jar" \
    && echo "${OTEL_AGENT_SHA256}  /opentelemetry-javaagent.jar" | sha256sum -c -

FROM eclipse-temurin:25-jre-alpine@sha256:56f273059de6b13a6b49fe0ded691ed2d0399bbee76156a8f2d385f7524a3d43
ARG SECURITY_REFRESH=local
RUN echo "security-refresh=${SECURITY_REFRESH}" > /dev/null \
    && apk update && apk upgrade --no-cache \
    && addgroup -S app \
    && adduser -S -G app app
WORKDIR /app
COPY --chown=app:app --from=build /app/target/*.jar app.jar
COPY --chown=app:app --from=otel-agent /opentelemetry-javaagent.jar opentelemetry-javaagent.jar
USER app
EXPOSE 8080
HEALTHCHECK --interval=10s --timeout=5s --start-period=30s --retries=6 \
    CMD wget -q -O /dev/null http://127.0.0.1:8080/actuator/health || exit 1
ENTRYPOINT ["java", "-jar", "app.jar"]
