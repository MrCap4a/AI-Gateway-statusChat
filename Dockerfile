# Build and test in a disposable Gradle/JDK stage.
FROM eclipse-temurin:17-jdk-jammy AS build
WORKDIR /src
COPY gradlew gradlew.bat build.gradle settings.gradle ./
COPY gradle/ gradle/
COPY src/ src/
RUN chmod +x gradlew && ./gradlew --no-daemon clean test bootJar --console=plain

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
RUN addgroup -S app && adduser -S -G app app
COPY --from=build --chown=app:app /src/build/libs/status-explainer-1.0.0.jar /app/app.jar
USER app:app
ENV SERVER_ADDRESS=0.0.0.0 SERVER_PORT=8080
EXPOSE 8080
HEALTHCHECK --interval=10s --timeout=3s --start-period=25s --retries=3 CMD wget -q --spider http://127.0.0.1:8080/ || exit 1
ENTRYPOINT ["java","-Xms32m","-Xmx192m","-XX:ActiveProcessorCount=2","-jar","/app/app.jar"]
