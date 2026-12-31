FROM node:24-bookworm-slim AS web
WORKDIR /build/frontend
COPY frontend/package*.json ./
RUN npm ci --no-audit --no-fund
COPY frontend/ ./
RUN npm run build

FROM maven:3.9.11-eclipse-temurin-21 AS build
WORKDIR /build/backend
COPY backend/pom.xml ./
RUN mvn -B dependency:go-offline
COPY backend/src/ ./src/
COPY --from=web /build/frontend/dist/ ./src/main/resources/static/
RUN mvn -B verify

FROM eclipse-temurin:21-jre-jammy
RUN groupadd --system orquestralog && useradd --system --gid orquestralog --home-dir /app orquestralog
WORKDIR /app
COPY --from=build --chown=orquestralog:orquestralog /build/backend/target/orquestralog-0.1.0.jar app.jar
USER orquestralog
EXPOSE 8080
ENTRYPOINT ["java","-XX:MaxRAMPercentage=70","-jar","app.jar"]
