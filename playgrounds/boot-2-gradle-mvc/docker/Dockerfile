FROM eclipse-temurin:21

WORKDIR /app

COPY build/libs/boot-2-gradle-mvc-0.0.2-SNAPSHOT.jar /app/application.jar

EXPOSE 8080

CMD ["java", "-jar", "/app/application.jar"]