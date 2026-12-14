FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY payment-service/target/payment-service-1.0.0-exec.jar app.jar
EXPOSE 8084
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
