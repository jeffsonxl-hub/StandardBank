FROM eclipse-temurin:17-jre-jammy

WORKDIR /app

COPY target/*.jar app.jar

USER 10001:10001

ENTRYPOINT ["java","-jar","/app/app.jar"]