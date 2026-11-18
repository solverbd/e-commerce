FROM node:22-alpine AS ui
WORKDIR /app
COPY package*.json ./
RUN npm ci --no-audit --no-fund
COPY frontend ./frontend
RUN npm run build

FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY backend/pom.xml ./
RUN mvn -B -ntp dependency:go-offline
COPY backend/src ./src
COPY --from=ui /app/frontend/dist ./src/main/resources/static
RUN mvn -B -ntp package

FROM eclipse-temurin:21-jre-jammy
WORKDIR /app
RUN groupadd --system fruitpop && useradd --system --gid fruitpop --home-dir /app fruitpop
COPY --from=build --chown=fruitpop:fruitpop /build/target/market-1.0.0.jar /app/market.jar
USER fruitpop
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=70", "-Duser.timezone=UTC", "-jar", "/app/market.jar"]
