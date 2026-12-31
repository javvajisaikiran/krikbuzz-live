FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN apk add --no-cache maven && mvn package -DskipTests -B

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S krikbuzz && adduser -S krikbuzz -G krikbuzz
COPY --from=build /app/target/*.jar app.jar
USER krikbuzz
EXPOSE 5000
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
