# The image receives only the jar built by Maven (./mvnw package): no build tool, no source code inside.
# Build: docker build -t lab:$(git rev-parse --short HEAD) .

# Stage 1: split the jar into layers, from the one that changes least (dependencies) to the one that changes most (our
# code). A new commit then rebuilds and pushes only the last layer, a few hundred kilobytes.
FROM eclipse-temurin:25-jre-alpine AS layers
WORKDIR /layers
COPY target/*.jar application.jar
RUN java -Djarmode=tools -jar application.jar extract --layers --destination extracted

# Stage 2: the image that runs.
FROM eclipse-temurin:25-jre-alpine
RUN addgroup -S lab && adduser -S lab -G lab
WORKDIR /application
COPY --from=layers /layers/extracted/dependencies/ ./
COPY --from=layers /layers/extracted/spring-boot-loader/ ./
COPY --from=layers /layers/extracted/snapshot-dependencies/ ./
COPY --from=layers /layers/extracted/application/ ./
USER lab
EXPOSE 8080
# JSON form: java is process 1 and receives the SIGTERM of docker stop itself, which starts the graceful shutdown.
# The heap follows the memory limit set in the Compose file.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "application.jar"]
