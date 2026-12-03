FROM eclipse-temurin:24-jdk AS build

WORKDIR /app

COPY mvnw .
COPY .mvn .mvn
COPY pom.xml .
RUN chmod +x mvnw
RUN ./mvnw -B dependency:go-offline

COPY src src
RUN ./mvnw -B clean package -DskipTests

FROM eclipse-temurin:24-jre

WORKDIR /app

# Executa a aplicacao com usuario sem privilegios (principio do menor privilegio).
RUN groupadd --system horus && useradd --system --gid horus --no-create-home horus \
    && mkdir -p /app/uploads && chown -R horus:horus /app

COPY --from=build --chown=horus:horus /app/target/*.jar app.jar

USER horus

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]
