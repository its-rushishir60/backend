FROM eclipse-temurin:25-jdk AS build
WORKDIR /app
COPY .mvn .mvn
COPY mvnw pom.xml ./
# Dependencies get their own layer, so a code change does not download them again.
RUN sh ./mvnw -B -q dependency:go-offline
COPY src src
RUN sh ./mvnw -B -q -DskipTests package

FROM eclipse-temurin:25-jre
WORKDIR /app
RUN useradd --system --uid 10001 app && mkdir uploads && chown app uploads
COPY --from=build /app/target/*.jar app.jar

ENV SERVER_ADDRESS=0.0.0.0 \
    UPLOAD_DIR=/app/uploads \
    JAVA_TOOL_OPTIONS=-XX:MaxRAMPercentage=70
# Blank on purpose: startup fails until a real secret is set, instead of using the development one.
ENV JWT_SECRET=""

USER app
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
