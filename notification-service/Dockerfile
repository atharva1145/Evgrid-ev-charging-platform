FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY notification-service/target/notification-service-1.0.0-exec.jar app.jar
EXPOSE 8085
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
