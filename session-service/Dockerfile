FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY session-service/target/session-service-1.0.0-exec.jar app.jar
EXPOSE 8083
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
