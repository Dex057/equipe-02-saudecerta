FROM eclipse-temurin:17-jdk-alpine AS build
WORKDIR /build
COPY .mvn .mvn
COPY mvnw servicos/agenda/pom.xml ./
COPY servicos/agenda/src servicos/agenda/src
RUN ./mvnw -B -f servicos/agenda/pom.xml -DskipTests package

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
RUN addgroup -S app && adduser -S app -G app
COPY --from=build /build/servicos/agenda/target/agenda-service-*.jar app.jar
USER app
EXPOSE 8081
ENTRYPOINT ["java", "-XX:+ExitOnOutOfMemoryError", "-jar", "app.jar"]
