# syntax=docker/dockerfile:1

FROM eclipse-temurin:25-jdk AS builder

WORKDIR /build

COPY .mvn/ .mvn/
COPY mvnw pom.xml ./

RUN sed -i 's/\r$//' mvnw && chmod +x mvnw

RUN ./mvnw -B dependency:go-offline

COPY src/ src/

RUN ./mvnw -B clean package -DskipTests

FROM eclipse-temurin:25-jre AS runtime

WORKDIR /app

RUN groupadd --system courier \
    && useradd --system --gid courier \
       --no-create-home courier

COPY --from=builder --chown=courier:courier \
    /build/target/courier-logistics-tracking-system-0.0.1-SNAPSHOT.jar \
    /app/app.jar

USER courier

EXPOSE 8080

ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=65.0 -XX:+ExitOnOutOfMemoryError"

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
