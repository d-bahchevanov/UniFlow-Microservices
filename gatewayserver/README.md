# Gateway Server

**Default port: `8072`** (shared [`gateway-server.yml`](https://github.com/d-bahchevanov/uniflow-config/blob/main/gateway-server.yml); the module's [`application.yml`](src/main/resources/application.yml) imports Config Server). The reactive gateway is the platform's external HTTP entry point and routes requests to domain services through Eureka. It rewrites service prefixes and validates a presented bearer token at the edge; backend services still enforce authentication and roles independently.

## Architecture & Dependencies

- Spring Cloud Gateway (WebFlux), JJWT, Actuator, Config Client, and Eureka Client.
- Routes to Identity, Profile, Academic, and Enrollment using discovery URIs `lb://IDENTITY`, `lb://PROFILE`, `lb://ACADEMIC`, and `lb://ENROLL`.
- No database, Kafka producer/consumer, or Feign client is declared in this module.
- The Enrollment route targets `lb://ENROLL`, while the service's checked-in application name is `enrollment`; confirm the registered service ID resolves to `ENROLL` in the deployment.

## REST API Endpoints

The gateway accepts all HTTP methods on these prefix routes and strips the prefix before forwarding. Authorization is enforced by each destination service.

| Method | Path | Required Role / Auth | Description |
|---|---|---|---|
| `ALL` | `/uniflow/identity/**` | Login is public; other routes require the backend's auth/role | Rewrites to `/...` and forwards to Identity. |
| `ALL` | `/uniflow/profile/**` | Authenticated; role depends on the Profile endpoint | Rewrites to `/...` and forwards to Profile. |
| `ALL` | `/uniflow/academic/**` | Authenticated; role depends on the Academic endpoint | Rewrites to `/...` and forwards to Academic. |
| `ALL` | `/uniflow/enroll/**` | Authenticated; role depends on the Enrollment endpoint | Rewrites to `/...` and forwards to Enrollment. |

For example, `/uniflow/identity/api/users/auth/login` reaches Identity as `/api/users/auth/login`. A missing or non-Bearer authorization header passes through the gateway filter; protected backend routes still reject unauthenticated requests. A presented but invalid Bearer token is rejected with `401 Unauthorized`.

**Edge header handling:** The filter removes caller-supplied `X-User-*` headers, including `X-User-Id` and `X-User-Role`, and `X-Username`. It does not derive or add these identity headers; the original `Authorization` header is forwarded. The response-time filter adds `X-Response-Time`.

## Data Model & Messaging / Integration Contracts

This module owns no JPA entities or database. It communicates with downstream services over routed HTTP; service-to-service calls and Kafka lifecycle events are owned by the domain modules.

## Running & Testing Locally

Run from the repository root after Config Server and Eureka are available. The port and JWT settings are supplied by shared configuration.

```bash
./mvnw -pl gatewayserver spring-boot:run
./mvnw -pl gatewayserver test
```

Configure `SPRING_CLOUD_CONFIG_URI` (defaults to `http://localhost:8071`), `EUREKA_CLIENT_SERVICEURL_DEFAULTZONE` (local default `http://localhost:8761/eureka/`), and `JWT_SECRET_KEY` (the same Base64-encoded key used by Identity and the validating services). On Windows, use the `mvnw.cmd` wrapper.