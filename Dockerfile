FROM node:22-alpine AS ui
WORKDIR /app
COPY package*.json ./
RUN npm ci --no-audit --no-fund
COPY frontend ./frontend
COPY admin ./admin
COPY backend/src ./backend/src
COPY backend/pom.xml ./backend/pom.xml
COPY scripts ./scripts
COPY tests ./tests
COPY docs ./docs
COPY .github/workflows ./.github/workflows
COPY .env.example .dockerignore .gitignore Dockerfile compose.yaml compose.app.yaml README.md playwright.config.js ./
RUN npm run build

FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY backend/pom.xml ./
RUN mvn -B -ntp dependency:go-offline
COPY backend/src ./src
COPY --from=ui /app/backend/target/backup-resources ./target/backup-resources
COPY --from=ui /app/frontend/dist ./src/main/resources/static
COPY --from=ui /app/admin/dist ./src/main/resources/static/admin
RUN mvn -B -ntp package

FROM eclipse-temurin:21-jre-jammy
WORKDIR /app
RUN groupadd --system zcommerce && useradd --system --gid zcommerce --home-dir /app zcommerce
COPY --from=build --chown=zcommerce:zcommerce /build/target/zcommerce-1.0.0.jar /app/zcommerce.jar
RUN mkdir -p /app/backups && chown zcommerce:zcommerce /app/backups
USER zcommerce
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=70", "-Duser.timezone=UTC", "-jar", "/app/zcommerce.jar"]
