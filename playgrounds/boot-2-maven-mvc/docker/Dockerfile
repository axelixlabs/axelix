FROM eclipse-temurin:17

WORKDIR /app

COPY target/boot-2-maven-mvc-2.7.18-SNAPSHOT.jar /app/application.jar

EXPOSE 8080

CMD ["java", "-jar", "/app/application.jar"]
