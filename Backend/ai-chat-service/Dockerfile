FROM maven:3.9-eclipse-temurin-21-alpine AS build

WORKDIR /build
COPY pom.xml .
COPY gymstore-common/pom.xml ./gymstore-common/
COPY gymstore-common/src ./gymstore-common/src

COPY api-gateway/pom.xml ./api-gateway/
COPY bff-service/pom.xml ./bff-service/
COPY ai-chat-service/pom.xml ./ai-chat-service/
COPY product-service/pom.xml ./product-service/
COPY inventory-service/pom.xml ./inventory-service/
COPY branch-service/pom.xml ./branch-service/
COPY cart-service/pom.xml ./cart-service/
COPY order-service/pom.xml ./order-service/
COPY payment-service/pom.xml ./payment-service/
COPY workflow-service/pom.xml ./workflow-service/
COPY notification-service/pom.xml ./notification-service/
COPY report-service/pom.xml ./report-service/

RUN mvn dependency:go-offline -pl ai-chat-service -am || true
COPY ai-chat-service/src ./ai-chat-service/src
RUN mvn clean package -pl ai-chat-service -am -DskipTests

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN apk add --no-cache curl && addgroup -S spring && adduser -S spring -G spring
COPY --from=build /build/ai-chat-service/target/*.jar app.jar
USER spring:spring
EXPOSE 8089
ENV SPRING_PROFILES_ACTIVE=docker
HEALTHCHECK --interval=30s --timeout=3s --start-period=60s --retries=3 \
  CMD curl -f http://localhost:8089/actuator/health || exit 1
ENTRYPOINT ["java", "-jar", "app.jar"]
