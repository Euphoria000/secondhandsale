# 后端 Dockerfile - 多阶段构建
FROM --platform=$BUILDPLATFORM maven:3-eclipse-temurin-17 AS builder
WORKDIR /app
COPY pom.xml .
RUN mvn -B -ntp dependency:go-offline
COPY src ./src
RUN mvn -B -ntp package && mkdir -p /release/uploads /release/inspection-private /release/logs \
    && cp target/*.jar /release/app.jar

FROM eclipse-temurin:17-jre-jammy
WORKDIR /app
COPY --from=builder --chown=10001:10001 /release/ /app/
USER 10001:10001

EXPOSE 8080

ENV JAVA_OPTS="-Xms256m -Xmx512m"
ENV SPRING_PROFILES_ACTIVE=prod

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
