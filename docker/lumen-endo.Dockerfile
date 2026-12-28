FROM maven:3.9.9-eclipse-temurin-11 AS build
WORKDIR /workspace
COPY . .
RUN ./mvnw -pl lumen-endo -am package -DskipTests

FROM eclipse-temurin:11-jre
WORKDIR /app
COPY --from=build /workspace/lumen-endo/target/lumen-endo-*.jar /app/lumen-endo.jar
ENTRYPOINT ["java", "-jar", "/app/lumen-endo.jar"]
