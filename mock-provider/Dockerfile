FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace
COPY .mvn .mvn
COPY mvnw pom.xml ./
COPY src src
RUN chmod +x mvnw
RUN --mount=type=cache,target=/root/.m2 \
    for i in 1 2 3 4; do \
      ./mvnw -q -DskipTests package && exit 0; \
      echo "Build attempt $i failed, retrying..."; sleep 5; \
    done; exit 1

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --create-home appuser
COPY --from=build /workspace/target/*.jar app.jar
USER appuser
EXPOSE 8090
ENTRYPOINT ["java", "-jar", "/app/app.jar"]