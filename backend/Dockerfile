FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml .
RUN mvn -B dependency:go-offline
COPY src src
RUN mvn -B clean verify
FROM eclipse-temurin:21-jre
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/* && groupadd --system --gid 10001 ncc && useradd --system --uid 10001 --gid ncc ncc
WORKDIR /app
COPY --from=build /src/target/nova-control-api.jar /app/nova-control-api.jar
RUN mkdir -p /app/history && touch /app/history/.keep && chown -R ncc:ncc /app/history && chmod 0750 /app/history
USER ncc
EXPOSE 8080
ENTRYPOINT ["java","-jar","/app/nova-control-api.jar"]
