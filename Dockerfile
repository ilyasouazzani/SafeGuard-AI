# Multi-stage build for SafeGuard AI

# Stage 1: Build stage with Maven
FROM maven:3.9.4-eclipse-temurin-21 AS builder

WORKDIR /app

# Copy pom.xml
COPY pom.xml .

# Download dependencies (this layer will be cached if pom.xml doesn't change)
RUN mvn dependency:go-offline -B

# Copy source code
COPY src ./src

# Build the application
RUN mvn clean package -DskipTests

# Stage 2: Runtime stage with minimal JRE
FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

# Create non-root user for security
RUN addgroup -g 1000 safeguard && \
    adduser -D -u 1000 -G safeguard safeguard

# Copy the built JAR from builder stage
COPY --from=builder /app/target/safeguard-ai-1.0.0.jar app.jar

# Create logs directory
RUN mkdir -p /app/logs && chown -R safeguard:safeguard /app

# Switch to non-root user
USER safeguard

# Health check
HEALTHCHECK --interval=30s --timeout=10s --start-period=5s --retries=3 \
    CMD wget --quiet --tries=1 --spider http://localhost:8080/actuator/health || exit 1

# Expose port
EXPOSE 8080

# Run the application
ENTRYPOINT ["java", "-jar", "app.jar"]
