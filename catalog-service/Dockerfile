# Stage 1: Build
FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /workspace

# Copy parent pom and module poms first (layer caching for dependencies)
COPY pom.xml /workspace/pom.xml
COPY common/pom.xml /workspace/common/pom.xml
COPY user-service/pom.xml /workspace/user-service/pom.xml
COPY api-gateway/pom.xml /workspace/api-gateway/pom.xml
COPY catalog-service/pom.xml /workspace/catalog-service/pom.xml

# Copy Maven wrapper
COPY .mvn /workspace/.mvn
COPY mvnw /workspace/mvnw
RUN chmod +x mvnw

# Download dependencies (cached unless pom changes)
RUN ./mvnw dependency:go-offline -pl common,catalog-service -am -q

# Copy source
COPY common/src /workspace/common/src
COPY catalog-service/src /workspace/catalog-service/src

# Build
RUN ./mvnw package -pl common,catalog-service -am -DskipTests -q \
    && mv catalog-service/target/*.jar app.jar \
    && java -Djarmode=tools -jar app.jar extract --layers --destination extracted

# Stage 2: Runtime
FROM eclipse-temurin:21-jre-alpine AS runtime

RUN addgroup -S appgroup && adduser -S appuser -G appgroup

WORKDIR /app

# Copy layers in order of change frequency (least → most)
COPY --from=build /workspace/extracted/dependencies/ ./
COPY --from=build /workspace/extracted/spring-boot-loader/ ./
COPY --from=build /workspace/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/extracted/application/ ./

USER appuser

EXPOSE 8082

HEALTHCHECK --interval=30s --timeout=3s --retries=3 \
    CMD wget -qO- http://localhost:8082/actuator/health || exit 1

ENTRYPOINT ["java", "-XX:+UseZGC", "-XX:MaxRAMPercentage=75.0", "org.springframework.boot.loader.launch.JarLauncher"]
