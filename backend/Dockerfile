# Backend image: build with Maven on JDK 21, run on a JRE as a non-root user.
# Build context is this folder:  docker build -t sagasia-backend backend

FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
# Dependencies first, so source changes don't re-download them.
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -B -q -Djava.version=21 dependency:go-offline
COPY src/ src/
# Tests run in CI; the image build only packages.
RUN ./mvnw -B -q -Djava.version=21 -DskipTests package \
    && cp target/sagasia-*.jar /app/app.jar

FROM eclipse-temurin:21-jre
RUN groupadd --system app && useradd --system --gid app --home-dir /app app
WORKDIR /app
COPY --from=build /app/app.jar app.jar
USER app
ENV SPRING_PROFILES_ACTIVE=prod \
    JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
