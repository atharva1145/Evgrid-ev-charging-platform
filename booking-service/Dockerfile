FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY booking-service/target/booking-service-1.0.0-exec.jar app.jar
EXPOSE 8082
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
