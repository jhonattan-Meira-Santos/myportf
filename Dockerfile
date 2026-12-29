FROM node:24-slim AS frontend
WORKDIR /app
COPY frontend/package*.json ./
RUN npm ci --no-fund --no-audit
COPY frontend/ ./
RUN npm run build

FROM eclipse-temurin:25-jdk AS backend
WORKDIR /app
COPY backend/.mvn .mvn
COPY backend/mvnw backend/pom.xml ./
RUN ./mvnw -q -B dependency:go-offline
COPY backend/src src
COPY --from=frontend /app/dist src/main/resources/static
RUN ./mvnw -q -B package -DskipTests

# Não troque por Alpine: a biblioteca nativa de WebP precisa da glibc.
FROM eclipse-temurin:25-jre
WORKDIR /app
RUN useradd --system --uid 10001 myportf && mkdir -p /dados/fotos && chown -R myportf /dados
COPY --from=backend /app/target/myportf-*.jar app.jar
USER myportf
EXPOSE 8095
ENTRYPOINT ["java", "--enable-native-access=ALL-UNNAMED", "-XX:MaxRAMPercentage=70", "-jar", "app.jar"]
