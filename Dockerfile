# Monólito do SaúdeCerta. Contexto na raiz do repositório, para incluir o componente seguranca-jwt.
FROM eclipse-temurin:17-jdk-alpine AS build
WORKDIR /build
COPY .mvn .mvn
COPY mvnw pom.xml ./
COPY componentes componentes
RUN ./mvnw -q -B -f componentes/seguranca-jwt/pom.xml install -DskipTests
COPY src src
RUN ./mvnw -q -B package -DskipTests

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
RUN addgroup -S app && adduser -S app -G app
COPY --from=build /build/target/saudecerta-*.jar app.jar
USER app
EXPOSE 8080
# Sem memória, o processo termina e o Docker o reinicia, em vez de ficar travado (seção 2.4).
ENTRYPOINT ["java", "-XX:+ExitOnOutOfMemoryError", "-jar", "app.jar"]
