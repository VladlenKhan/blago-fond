FROM maven:3.9.11-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
COPY src src
RUN --mount=type=cache,target=/root/.m2 mvn -B package

FROM eclipse-temurin:21-jre-jammy
WORKDIR /app
RUN groupadd --system fund && useradd --system --gid fund fund
COPY --from=build /build/target/charity-fund-backend-1.0.0.jar /app/app.jar
USER fund
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
