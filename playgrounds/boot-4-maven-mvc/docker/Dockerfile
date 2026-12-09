FROM eclipse-temurin:17

WORKDIR /app

COPY target/boot-4-maven-mvc-4.0.7-SNAPSHOT.jar /app/application.jar

EXPOSE 8080

CMD ["java", "-jar", "/app/application.jar"]
