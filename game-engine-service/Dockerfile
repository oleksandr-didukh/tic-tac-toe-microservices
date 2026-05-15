FROM maven:3.9-eclipse-temurin-25 AS builder
WORKDIR /app

# Copy the entire project context (required for multi-module Maven build)
COPY . .

# Build the game-engine-service and its required dependencies
RUN mvn clean package -pl game-engine-service -am -Dmaven.test.skip=true

# Use a JRE-only base image for the runtime stage to minimize image size
FROM eclipse-temurin:25-jre
WORKDIR /app

# Install curl for container health checks
RUN apt-get update && apt-get install -y curl && rm -rf /var/lib/apt/lists/*

# Run as a non-root user for better security
RUN groupadd -r spring && useradd -r -g spring spring

# Copy the executable Spring Boot JAR from the builder stage
COPY --from=builder --chown=spring:spring /app/game-engine-service/target/*-exec.jar app.jar

# JVM options for microservice startup
ENV JAVA_TOOL_OPTIONS="-XX:+UseCompactObjectHeaders"

RUN cat <<'EOF' > /usr/local/bin/docker-entrypoint.sh
#!/bin/sh
set -eu
JAVA_OPTS="${JAVA_TOOL_OPTIONS:-}"
echo "Starting service with JVM options: ${JAVA_OPTS}"
exec java ${JAVA_OPTS} -jar /app/app.jar
EOF
RUN chmod +x /usr/local/bin/docker-entrypoint.sh

# Switch to the non-root user
USER spring:spring

EXPOSE 28080

# Use exec form to allow proper signal handling
ENTRYPOINT ["/usr/local/bin/docker-entrypoint.sh"]
