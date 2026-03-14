# ============================================================
# Dockerfile – Trade Analytics Platform
# Multi-stage build for a lean production image
# ============================================================

# ---------- Stage 1: Build ----------
FROM eclipse-temurin:17-jdk-alpine AS builder

WORKDIR /app

# Copy Maven wrapper and POM first (cache dependency layer)
COPY pom.xml ./
COPY .mvn/ .mvn/
COPY mvnw ./

# Download dependencies (cached unless pom.xml changes)
RUN chmod +x mvnw && ./mvnw dependency:go-offline -B

# Copy source and build the JAR (skip tests – run separately in CI)
COPY src/ src/
RUN ./mvnw package -DskipTests -B

# ---------- Stage 2: Runtime ----------
FROM eclipse-temurin:17-jre-alpine AS runtime

# Non-root user for security
RUN addgroup -S trading && adduser -S trading -G trading
USER trading

WORKDIR /app

# Copy built artifact from builder stage
COPY --from=builder /app/target/trade-analytics-platform-1.0.0.jar app.jar

# Create logs directory
RUN mkdir -p logs

# Expose application port
EXPOSE 8080

# JVM tuning for containerized environments
ENV JAVA_OPTS="-Xms256m -Xmx512m -XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0"

# Health check via actuator
HEALTHCHECK --interval=30s --timeout=10s --start-period=60s --retries=3 \
    CMD wget -qO- http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
