# syntax=docker/dockerfile:1

# ---- Giai đoạn build: biên dịch và đóng gói jar (bỏ qua test) ----
FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace

# Copy wrapper + pom trước để tận dụng cache layer của Maven dependency.
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN chmod +x mvnw && ./mvnw -B -q dependency:go-offline

COPY src src
RUN ./mvnw -B -DskipTests package \
    && cp target/backend-*.jar /workspace/app.jar

# ---- Giai đoạn chạy: JRE nhỏ gọn, chạy bằng user không phải root ----
FROM eclipse-temurin:21-jre-alpine AS runtime
RUN addgroup -S sotro && adduser -S -G sotro -H -s /sbin/nologin sotro
WORKDIR /app
COPY --from=build --chown=sotro:sotro /workspace/app.jar app.jar

USER sotro
EXPOSE 8080

ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"

# Spring Boot + Flyway khởi động mất một lúc, nên cho start-period dài.
HEALTHCHECK --interval=30s --timeout=5s --start-period=90s --retries=3 \
    CMD wget -qO- http://localhost:8080/actuator/health >/dev/null || exit 1

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
