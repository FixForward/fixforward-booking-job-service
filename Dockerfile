FROM eclipse-temurin:21-jre
RUN apt-get update \
    && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && useradd --system --uid 10001 --create-home appuser
WORKDIR /app
COPY --chown=10001:10001 target/booking-job-service-0.0.1-SNAPSHOT.jar app.jar
USER 10001:10001
EXPOSE 8086
HEALTHCHECK --interval=15s --timeout=5s --start-period=60s --retries=6 \
    CMD curl --fail --silent http://localhost:8086/actuator/health/readiness || exit 1
ENTRYPOINT ["java","-jar","/app/app.jar"]
