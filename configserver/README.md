# Config Server

**Default port: `8071`**, set directly in [`application.yml`](src/main/resources/application.yml). Config Server centralizes runtime configuration for UniFlow services using a Git-backed Spring Cloud Config repository. It serves the shared and application-specific property files from the repository's `main` branch; the remote repository is [d-bahchevanov/uniflow-config](https://github.com/d-bahchevanov/uniflow-config).

## Architecture & Dependencies

- Spring Cloud Config Server and Spring Boot Actuator.
- The checked-in configuration activates the `git` profile, clones the repository on startup, uses label `main`, enables force-pull, and sets a five-second Git timeout.
- The service reads the remote Git repository; domain services and Gateway are its Config Clients. No database, Eureka client, Kafka, or Feign client is declared.

## Configuration & Operational Endpoints

The remote repository contains shared `application.yml` settings and service-specific files such as `identity.yml`, `academic.yml`, `profile.yml`, `enrollment.yml`, `gateway-server.yml`, and `eurekaserver.yml`. Service configuration is requested by application name and profile.

| Method | Path | Description |
|---|---|---|
| `GET` | `/{application}/{profile}` | Return configuration for an application/profile, for example `/identity/default`. |
| `GET` | `/{application}/{profile}/{label}` | Return configuration for the specified Git label. |
| `GET` | `/actuator/health` | Actuator health status. |
| `GET` | `/actuator/health/readiness` | Readiness probe enabled in the checked-in configuration. |
| `GET` | `/actuator/health/liveness` | Liveness probe enabled in the checked-in configuration. |

The checked-in configuration exposes all Actuator web endpoints; restrict management access appropriately before production deployment. The Config Server's health URL is `http://localhost:8071/actuator/health`.

## Running & Testing Locally

Run from the repository root. The Git repository must be reachable at startup; service modules use `SPRING_CLOUD_CONFIG_URI` to locate this server.

```bash
./mvnw -pl configserver spring-boot:run
./mvnw -pl configserver test
```

The source configuration sets the Git URI and label directly. If overriding them, use Spring Cloud Config's `spring.cloud.config.server.git.uri` and `spring.cloud.config.server.git.default-label` properties. The Compose setup passes `GITHUB_TOKEN` through for environments that require Git authentication. On Windows, use the `mvnw.cmd` wrapper.