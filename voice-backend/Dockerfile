FROM gradle:8.12-jdk21 AS builder
WORKDIR /app
COPY settings.gradle.kts gradle.properties build.gradle.kts ./
COPY src ./src
RUN gradle --no-daemon installDist

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=builder /app/build/install/fatora-voice-backend /app

ENV PORT=8080
ENV HOST=0.0.0.0
EXPOSE 8080

CMD ["/app/bin/fatora-voice-backend"]
