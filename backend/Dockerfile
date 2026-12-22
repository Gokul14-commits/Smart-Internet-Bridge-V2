FROM maven:3.9.9-eclipse-temurin-21 AS build

WORKDIR /app

COPY pom.xml .
COPY src ./src

RUN mvn -B clean package -DskipTests

FROM eclipse-temurin:21-jre

WORKDIR /app

COPY --from=build /app/target/smart-internet-bridge-2.0.0.jar app.jar

EXPOSE 5000

CMD ["sh", "-c", "java -Dserver.port=${PORT:-5000} -jar app.jar"]
