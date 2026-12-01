# syntax=docker/dockerfile:1

FROM eclipse-temurin:25-jdk-noble AS build
WORKDIR /build

COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
# Permite construir também a partir de um checkout com finais de linha do Windows.
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw

COPY src/ src/
# Compila e executa os testes dentro do container; não exige Java/Maven no host.
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -ntp verify

FROM eclipse-temurin:25-jre-noble AS runtime
WORKDIR /app

COPY --from=build --chown=10001:10001 /build/target/spring-security-api-1.0.0-SNAPSHOT.jar app.jar

USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
