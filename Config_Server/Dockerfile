FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
# Maven downloads stay in Docker's build cache; locked because ~/.m2 is not safe for parallel writes
RUN --mount=type=cache,target=/root/.m2,sharing=locked mvn package -DskipTests -B

FROM eclipse-temurin:21-jre
WORKDIR /app
# JGit keeps a settings file in the home folder
RUN groupadd --system spring && useradd --system --create-home --gid spring spring
COPY --from=build /app/target/*.jar app.jar
USER spring
EXPOSE 8888
ENTRYPOINT ["java", "-jar", "app.jar"]
