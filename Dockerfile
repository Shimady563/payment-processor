FROM bellsoft/liberica-runtime-container:jre-25-slim-glibc AS optimizer
WORKDIR /optimizer

ARG JAR_FILE=/build/libs/*.jar

COPY ${JAR_FILE} application.jar

RUN java -Djarmode=tools -jar application.jar extract --layers --destination extracted

FROM bellsoft/liberica-runtime-container:jre-25-slim-glibc AS runtime
WORKDIR /application

ARG UID=10001
ARG USERNAME=appuser

RUN adduser \
    --disabled-password \
    --gecos "" \
    --home "/nonexistent" \
    --shell "/sbin/nologin" \
    --no-create-home \
    --uid "${UID}" \
    ${USERNAME}

COPY environment/opentelemetry-javaagent.jar opentelemetry-javaagent.jar

ENV OTEL_SERVICE_NAME="payment-processor"
ENV OTEL_METRIC_EXPORT_INTERVAL="10000"
ENV OTEL_TRACES_SAMPLER="parentbased_traceidratio"
ENV OTEL_TRACES_SAMPLER_ARG="1.0"
ENV OTEL_PROPAGATORS="tracecontext,baggage"
ENV OTEL_INSTRUMENTATION_MICROMETER_ENABLED="true"
ENV JAVA_TOOL_OPTIONS="-javaagent:/application/opentelemetry-javaagent.jar"

USER ${USERNAME}

EXPOSE 8080

COPY --from=optimizer /optimizer/extracted/dependencies ./
COPY --from=optimizer /optimizer/extracted/spring-boot-loader ./
COPY --from=optimizer /optimizer/extracted/snapshot-dependencies ./
COPY --from=optimizer /optimizer/extracted/application ./

ENTRYPOINT ["java", "-jar", "application.jar"]