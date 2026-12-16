# Nanya Établissement: one image with the server and the web application.
FROM eclipse-temurin:17-jdk-alpine AS build
WORKDIR /src
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -B -q dependency:go-offline
COPY src src
COPY web web
RUN ./mvnw -B -q -DskipTests package && cp target/nanya-etablissement-*.jar /app.jar

FROM eclipse-temurin:17-jre-alpine
RUN addgroup -S nanya && adduser -S nanya -G nanya && mkdir -p /data/uploads && chown -R nanya:nanya /data
USER nanya
WORKDIR /data
COPY --from=build /app.jar /app/nanya.jar
ENV SPRING_PROFILES_ACTIVE=prod \
    NANYA_STORAGE_DIR=/data/uploads \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=70 -Duser.timezone=UTC"
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=5s --start-period=90s --retries=3 \
  CMD wget -q -O /dev/null http://localhost:8080/actuator/health || exit 1
ENTRYPOINT ["java", "-jar", "/app/nanya.jar"]
