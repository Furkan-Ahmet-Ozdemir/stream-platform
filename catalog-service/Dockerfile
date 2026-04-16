# Stage 1: Build
FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /workspace

COPY pom.xml /workspace/pom.xml
COPY common/pom.xml /workspace/common/pom.xml
COPY user-service/pom.xml /workspace/user-service/pom.xml
COPY api-gateway/pom.xml /workspace/api-gateway/pom.xml
COPY catalog-service/pom.xml /workspace/catalog-service/pom.xml

COPY .mvn /workspace/.mvn
COPY mvnw /workspace/mvnw
RUN chmod +x mvnw

RUN ./mvnw dependency:go-offline -pl common,catalog-service -am -q || true

COPY common/src /workspace/common/src
COPY catalog-service/src /workspace/catalog-service/src

RUN ./mvnw package -pl common,catalog-service -am -DskipTests -q

# Stage 2: Runtime
FROM eclipse-temurin:21-jre-alpine AS runtime

RUN addgroup -S appgroup && adduser -S appuser -G appgroup

WORKDIR /app

COPY --from=build /workspace/catalog-service/target/*.jar app.jar

USER appuser

EXPOSE 8082

HEALTHCHECK --interval=30s --timeout=3s --retries=3 \
    CMD wget -qO- http://localhost:8082/actuator/health || exit 1

ENTRYPOINT ["java", "-XX:+UseZGC", "-XX:MaxRAMPercentage=75.0", "-jar", "app.jar"]
