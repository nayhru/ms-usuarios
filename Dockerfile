# Etapa 1: compila el jar con Maven
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B -DskipTests package

# Etapa 2: imagen liviana solo con el JRE
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S app && adduser -S app -G app
COPY --from=build /app/target/*.jar app.jar
USER app
# El wallet de Oracle se monta en /app/wallet y la configuracion llega por variables de entorno
ENV TNS_ADMIN=/app/wallet \
    JAVA_TOOL_OPTIONS="-Xms128m -Xmx320m"
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "app.jar"]
