FROM node:24-alpine AS tela
WORKDIR /app/frontend
COPY frontend/package*.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

FROM maven:3.9-eclipse-temurin-21 AS api
WORKDIR /app
COPY backend/ ./
COPY --from=tela /app/backend/src/main/resources/static ./src/main/resources/static
# Roda os testes: se algum falhar, a versão não vai ao ar
RUN mvn -B -ntp package

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=api /app/target/financas-pessoais-0.1.0.jar app.jar
ENV SPRING_PROFILES_ACTIVE=vercel
CMD ["java", "-XX:+UseSerialGC", "-XX:TieredStopAtLevel=1", "-XX:MaxRAMPercentage=70", "-jar", "app.jar"]
