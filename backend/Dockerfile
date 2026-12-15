# syntax=docker/dockerfile:1

# ---- Giai đoạn build: biên dịch jar trên kiến trúc của máy build ----
# Jar không phụ thuộc CPU. BuildKit gán BUILDPLATFORM = máy đang build (runner amd64),
# nên Maven chạy native, không qua QEMU, kể cả khi image đích là linux/arm64.
# File jar được copy sang giai đoạn runtime đúng kiến trúc đích.
FROM --platform=$BUILDPLATFORM eclipse-temurin:21-jdk AS build
WORKDIR /workspace

# Copy wrapper + pom trước để tận dụng cache layer của Maven dependency.
COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN chmod +x mvnw && ./mvnw -B -q dependency:go-offline

COPY src src
RUN ./mvnw -B -DskipTests package \
    && cp target/backend-*.jar /workspace/app.jar

# ---- Giai đoạn chạy: JRE đúng kiến trúc đích (amd64 hoặc arm64), user không phải root ----
FROM eclipse-temurin:21-jre-alpine AS runtime
# wget cho HEALTHCHECK. Bản JRE alpine không đóng kèm wget.
RUN apk add --no-cache wget \
    && addgroup -S sotro && adduser -S -G sotro -H -s /sbin/nologin sotro
WORKDIR /app
COPY --from=build --chown=sotro:sotro /workspace/app.jar app.jar

USER sotro
EXPOSE 8080

# MaxRAMPercentage chỉ đúng khi container có trần nhớ (cgroup).
# docker-compose.ghcr.yml đặt mem_limit 768m: heap tối đa khoảng 75% × 768 MB ≈ 576 MB,
# phần còn lại cho metaspace, thread và bộ đệm. Không có trần thì JVM lấy RAM của cả máy chủ.
# ExitOnOutOfMemoryError để process thoát và Docker khởi động lại, thay vì chạy nửa vời.
ENV JAVA_TOOL_OPTIONS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0 -XX:InitialRAMPercentage=40.0 -XX:+ExitOnOutOfMemoryError"

# Spring Boot + Flyway khởi động mất một lúc, nên cho start-period dài.
HEALTHCHECK --interval=30s --timeout=5s --start-period=90s --retries=3 \
    CMD wget -qO- http://localhost:8080/actuator/health >/dev/null || exit 1

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
