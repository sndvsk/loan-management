# ---- Build stage: compile + package with the Maven wrapper ----
FROM eclipse-temurin:25-jdk AS build
WORKDIR /workspace

# Resolve dependencies first so this layer caches between code changes
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
# exec bit is often lost on Windows checkouts — don't let the build die on "permission denied"
RUN chmod +x mvnw && ./mvnw -q -B dependency:go-offline

# Build the app
COPY src/ src/
RUN ./mvnw -q -B clean package -DskipTests

# ---- Runtime stage ----
# JDK (not JRE) so both `java` and `javac` are present in the running container.
FROM eclipse-temurin:25-jdk
WORKDIR /app
COPY --from=build /workspace/target/*.jar app.jar
EXPOSE 8080
# The app itself is launched with a plain `java -jar`:
ENTRYPOINT ["java", "-jar", "app.jar"]
