# Golden Visa Greece Homes

[![build](https://github.com/Kalfask/greekgoldenvisahomes/actions/workflows/build.yml/badge.svg?branch=main)](https://github.com/Kalfask/greekgoldenvisahomes/actions/workflows/build.yml)

Internal codename: **agora**.

## Run locally

Prerequisites: Java 25 and Docker.

```shell
cd backend
./mvnw spring-boot:run -Dspring-boot.run.profiles=local   # Windows: .\mvnw spring-boot:run "-Dspring-boot.run.profiles=local"
```

Spring Boot starts the services in the root `compose.yaml` (PostGIS, RabbitMQ, Mailpit) automatically and connects to them.

- App health: http://localhost:8080/actuator/health
- RabbitMQ management: http://localhost:15672 (guest / guest)
- Mailpit: http://localhost:8025

Run all tests (unit + Testcontainers integration tests):

```shell
cd backend
./mvnw verify
```
