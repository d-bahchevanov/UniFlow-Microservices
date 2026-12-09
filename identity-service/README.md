# Identity Service

**Default port: `8080`** (from the shared [`identity.yml`](https://github.com/d-bahchevanov/uniflow-config/blob/main/identity.yml); this module's [`application.yml`](src/main/resources/application.yml) imports Config Server). Identity owns user accounts and credentials, authenticates users, and issues signed JWTs used by the other services. Administrative account creation and maintenance are managed here; user lifecycle changes are sent to Profile asynchronously.

## Architecture & Dependencies

- Spring Boot Web, Spring Security, Bean Validation, Spring Data JPA, and PostgreSQL.
- JJWT for stateless bearer-token issuance and validation; Actuator, Eureka Client, and Config Client for platform integration.
- Spring Kafka publishes user lifecycle events. The OpenFeign starter is present in the POM, but this module currently declares no Feign client.
- Upstream: PostgreSQL and the Config Server. Downstream: Profile Service through Kafka; Eureka provides discovery.

## REST API Endpoints

All paths below are service-local. Through Gateway, prefix them with `/uniflow/identity`.

| Method | Path | Required Role / Auth | Description |
|---|---|---|---|
| `POST` | `/api/users/auth/login` | Public | Verify credentials and return a signed JWT (`202 Accepted`). |
| `POST` | `/api/users/create` | `ADMIN` | Create an account (`201 Created`). |
| `PUT` | `/api/users/me/update` | Authenticated | Update the current user's profile details. |
| `GET` | `/api/users/get/id/{id}` | `ADMIN` | Fetch an account by ID. |
| `GET` | `/api/users/get/username/{username}` | `ADMIN` | Fetch an account by username. |
| `GET` | `/api/users/list` | `ADMIN` | List accounts. |
| `DELETE` | `/api/users/delete/id/{id}` | `ADMIN` | Delete an account by ID and publish a deletion event. |
| `DELETE` | `/api/users/delete/username/{username}` | `ADMIN` | Delete an account by username and publish a deletion event. |

## Data Model & Messaging / Integration Contracts

**Database entity:** `User`, stored in table `uni_user`; fields include `id`, `firstName`, `lastName`, unique `username`, unique `email`, encoded `password`, `role`, `age`, unique `phoneNumber`, `createdAt`, and `updatedAt`.

**JWT:** Subject is the username; claims include `userId` and `role`. The configured issuer defaults to `uniflow-identity-service`. Identity reads `security.jwt.token.secret-key`, `security.jwt.token.expire-length`, and `security.jwt.token.issuer`; the shared configuration maps the secret from `JWT_SECRET_KEY`.

**Kafka events produced for Profile** (message key is the user ID):

| Topic | Payload | Purpose |
|---|---|---|
| `user-created` | `UserRegisteredEvent`: `userId`, names, username, email, role | Provision a profile after account creation. |
| `user-updated` | `UserUpdateEvent`: `userId`, `firstName`, `lastName` | Synchronize name changes. |
| `user-deleted` | User ID (`Long`) | Remove the corresponding profile. |

## Running & Testing Locally

Run from the repository root. Start Config Server, Eureka, PostgreSQL, and Kafka as needed; the default Config Client URI is `http://localhost:8071`. Runtime port, datasource settings, and JWT lifetime are supplied by shared configuration.

```bash
./mvnw -pl identity-service spring-boot:run
./mvnw -pl identity-service test
```

Required runtime settings include `JWT_SECRET_KEY` (Base64-encoded and shared with token-validating services), `SPRING_DATASOURCE_URL` and configured PostgreSQL credentials, `EUREKA_CLIENT_SERVICEURL_DEFAULTZONE`, and `SPRING_KAFKA_BOOTSTRAP_SERVERS`. `APP_ADMIN_USERNAME` and `APP_ADMIN_PASSWORD` are optional; the bootstrap seeder creates an initial administrator only when both are non-blank and no admin exists. On Windows, use the `mvnw.cmd` wrapper.
