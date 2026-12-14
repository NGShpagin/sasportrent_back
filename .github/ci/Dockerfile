# syntax=docker/dockerfile:1
# CI receives just the executable Spring Boot jar from Maven verify.
FROM eclipse-temurin:25-jre AS extract
WORKDIR /workspace
COPY *.jar app.jar
RUN java -Djarmode=tools -jar app.jar extract --layers --launcher --destination extracted

# ---- runtime ----
FROM eclipse-temurin:25-jre
# curl is only needed for the container healthcheck (the JRE image does not ship it)
RUN apt-get update && apt-get install -y --no-install-recommends curl \
 && rm -rf /var/lib/apt/lists/* \
 && groupadd --system app && useradd --system --gid app --no-create-home app
WORKDIR /app
# Independent layers let BuildKit reuse dependencies when only application classes change.
COPY --link --from=extract /workspace/extracted/dependencies/ ./
COPY --link --from=extract /workspace/extracted/spring-boot-loader/ ./
COPY --link --from=extract /workspace/extracted/snapshot-dependencies/ ./
COPY --link --from=extract /workspace/extracted/application/ ./
USER app
ARG PORT
EXPOSE ${PORT}
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS org.springframework.boot.loader.launch.JarLauncher"]
