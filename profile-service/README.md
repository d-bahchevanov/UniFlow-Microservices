# Profile Service

**Default port: `8081`** (shared [`profile.yml`](https://github.com/d-bahchevanov/uniflow-config/blob/main/profile.yml); the module's [`application.yml`](src/main/resources/application.yml) imports Config Server). Profile owns user-facing profile records and academic affiliations, synchronized with Identity lifecycle events. It validates and resolves faculty/specialization data through Academic and serves student/professor context to downstream services.

## Architecture & Dependencies

- Spring Boot Web, Spring Security, Bean Validation, Spring Data JPA, PostgreSQL, JJWT, Actuator, Config Client, and Eureka Client.
- Spring Cloud OpenFeign calls Academic Service; Spring Kafka consumes Identity lifecycle events.
- Upstream: Identity (Kafka) and Academic (Feign). Downstream: Profile API is used by Academic and Enrollment. Feign forwards the inbound `Authorization` header when present.

## REST API Endpoints

All paths below are service-local paths declared by the [`ProfileController`](src/main/java/com/uniflow/profileservice/controller/ProfileController.java). Through Gateway, prefix them with `/uniflow/profile`; Gateway removes that prefix before forwarding. The [`SecurityFilterChainConfig`](src/main/java/com/uniflow/profileservice/security/config/SecurityFilterChainConfig.java) requires authentication for all routes, with the role restrictions shown below. Both search routes accept a `ProfileRequestDto` request body despite using `GET`.

| Method | Path | Required Role / Auth | Description |
|---|---|---|---|
| `GET` | `/profiles/me` | Authenticated | View the current user's profile. |
| `GET` | `/profiles/me/faculty-context` | `PROFESSOR` | Return the current professor's faculty context. |
| `GET` | `/profiles/profile/{username}` | `ADMIN` | View a profile by username. |
| `GET` | `/profiles/search/student` | Authenticated, any role | Search student profiles by first and last name. |
| `GET` | `/profiles/search/professor` | Authenticated, any role | Search professor profiles by first and last name. |
| `PUT` | `/profiles/profile/update/{username}` | `ADMIN` | Update a profile and academic affiliation. |
| `DELETE` | `/profiles/delete/{id}` | `ADMIN` | Delete a profile by user ID. |
| `GET` | `/profiles/academic-info` | Authenticated | Return the current student's specialization and year for Academic. |

## Data Model & Messaging / Integration Contracts

**Database entity:** [`Profile`](src/main/java/com/uniflow/profileservice/model/Profile.java) owns `id`, `userId`, username, email, `password`, first/last names, `facultyId`, `specializationId`, `yearOfStudy`, `role`, `academicTitle`, and creation/update timestamps. The academic IDs are scalar references resolved through Academic, not cross-database JPA relations.

**Feign client:** [`AcademyClient`](src/main/java/com/uniflow/profileservice/client/AcademyClient.java) validates a faculty ID and a faculty/specialization pair, and resolves faculty/specialization names and IDs through Academic's internal endpoints. The [`FeignConfig`](src/main/java/com/uniflow/profileservice/client/FeignConfig.java) forwards the inbound `Authorization` header when available.

**Kafka consumers:** all listeners use group `profile-group`.

| Topic | Payload | Purpose |
|---|---|---|
| `user-created` | `UserRegisteredEvent`: `userId`, names, username, email, role | Create a profile from a new Identity account. |
| `user-updated` | `UserUpdateEvent`: `userId`, `firstName`, `lastName` | Synchronize user-name changes. |
| `user-deleted` | User ID (`Long`) | Delete the corresponding profile. |

## Running & Testing Locally

Run from the repository root. Start Config Server, Eureka, PostgreSQL, and Kafka for a full local run. The profile database is `profile_db`; shared configuration provides runtime port and datasource properties.

```bash
./mvnw -pl profile-service spring-boot:run
./mvnw -pl profile-service test
```

Set `SPRING_CLOUD_CONFIG_URI` (defaults to `http://localhost:8071`), `SPRING_DATASOURCE_URL` and configured PostgreSQL credentials, `JWT_SECRET_KEY` (Base64-encoded and shared with Identity), `SPRING_KAFKA_BOOTSTRAP_SERVERS` (host default `localhost:9092`), and `EUREKA_CLIENT_SERVICEURL_DEFAULTZONE` (local default `http://localhost:8761/eureka/`). On Windows, use the `mvnw.cmd` wrapper.