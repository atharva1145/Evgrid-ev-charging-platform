FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY station-service/target/station-service-1.0.0-exec.jar app.jar
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
