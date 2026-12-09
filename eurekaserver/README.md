# Eureka Server

**Default port: `8761`** (shared [`eurekaserver.yml`](https://github.com/d-bahchevanov/uniflow-config/blob/main/eurekaserver.yml); the module's [`application.yml`](src/main/resources/application.yml) imports Config Server). Eureka provides service registration and discovery for the UniFlow applications. It is a standalone registry and dashboard; it does not own domain data or communicate with a database.

## Architecture & Dependencies

- Spring Cloud Netflix Eureka Server, Spring Cloud Config Client, and Spring Boot Actuator.
- The shared Eureka configuration disables self-registration and registry fetching for the server itself; service clients register through the Eureka API.
- Upstream: Config Server. Downstream: registered service instances used by Gateway and OpenFeign clients. No database, Kafka, or Feign client is declared.

## Configuration & Operational Endpoints

The Eureka service's central configuration is in `eurekaserver.yml` in the [shared configuration repository](https://github.com/d-bahchevanov/uniflow-config/tree/main); common Actuator settings are in `application.yml`. The Config Server lookup is `http://localhost:8071/eurekaserver/default`.

| URL | Description |
|---|---|
| `http://localhost:8761/` | Eureka registration dashboard. |
| `http://localhost:8761/eureka/` | Eureka client registration/discovery API base URL. |
| `http://localhost:8761/actuator/health` | Actuator health status. |
| `http://localhost:8761/actuator/health/readiness` | Readiness probe used by the local Compose health check. |
| `http://localhost:8761/actuator/health/liveness` | Liveness probe enabled by central configuration. |

## Running & Testing Locally

Run from the repository root after Config Server is available. The service port and Eureka settings are supplied by the central `eurekaserver.yml` configuration.

```bash
./mvnw -pl eurekaserver spring-boot:run
./mvnw -pl eurekaserver test
```

Set `SPRING_CLOUD_CONFIG_URI` (defaults to `http://localhost:8071`). Service clients use `EUREKA_CLIENT_SERVICEURL_DEFAULTZONE`; the local default in shared configuration is `http://localhost:8761/eureka/`. On Windows, use the `mvnw.cmd` wrapper.