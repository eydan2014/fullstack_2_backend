FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY . .
ARG SERVICIO
RUN mvn -B -pl "${SERVICIO}" -am -DskipTests package && cp "${SERVICIO}"/target/*.jar /app/servicio.jar

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/servicio.jar ./servicio.jar
USER 10001
ENTRYPOINT ["java", "-jar", "/app/servicio.jar"]
