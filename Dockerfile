# Stage 1: Build WAR bằng Maven + JDK 21
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace

# Tải trước dependencies để tận dụng Docker cache
COPY pom.xml .
RUN mvn dependency:go-offline -B

# Copy mã nguồn và đóng gói executable WAR
COPY src ./src
RUN mvn clean package -DskipTests -B

# Stage 2: Runtime nhẹ với JRE 21 Alpine
FROM eclipse-temurin:21-jre-alpine AS runtime
RUN apk add --no-cache tzdata curl \
    && addgroup -S appgroup \
    && adduser -S appuser -G appgroup

ENV TZ=Asia/Ho_Chi_Minh
WORKDIR /app

COPY --from=build /workspace/target/bookingsystem-*.war /app/app.war
RUN chown appuser:appgroup /app/app.war

USER appuser
EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=45s --retries=3 \
    CMD curl -fsS http://localhost:8080/login || exit 1

ENTRYPOINT ["java", "-Djava.security.egd=file:/dev/./urandom", "-jar", "/app/app.war"]
