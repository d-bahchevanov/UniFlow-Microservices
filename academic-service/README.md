# Academic Service

**Default port: `8090`** (shared [`academic.yml`](https://github.com/d-bahchevanov/uniflow-config/blob/main/academic.yml); the module's [`application.yml`](src/main/resources/application.yml) imports Config Server). Academic owns the catalog hierarchy of faculties, specializations, and subjects, including their local relationships and year-of-study eligibility. It also exposes lookup and validation operations used by Profile and Enrollment.

## Architecture & Dependencies

- Spring Boot Web, Spring Security, Bean Validation, Spring Data JPA, PostgreSQL, JJWT, Actuator, Config Client, and Eureka Client.
- `ProfileClient` uses Spring Cloud OpenFeign to fetch the current student's academic information; inbound `Authorization` is copied to Feign requests when present.
- Enrollment and Profile call Academic's catalog endpoints; Config Server supplies external settings and Eureka provides discovery. No Kafka listener or producer is declared.

## REST API Endpoints

All paths are service-local. Through Gateway, prefix them with `/uniflow/academic`. Unless a role is specified, a valid authenticated request is required.

| Method | Path | Required Role / Auth | Description |
|---|---|---|---|
| `POST` | `/faculty/create` | `ADMIN` | Create a faculty. |
| `GET` | `/faculty/get` | Authenticated | List faculties. |
| `GET` | `/faculty/get/{name}` | Authenticated | Get a faculty by name. |
| `GET` | `/faculty/admin/get/{id}` | `ADMIN` | Get a faculty by ID. |
| `GET` | `/faculty/internal/get/id/{id}` | Authenticated | Resolve faculty name from ID. |
| `GET` | `/faculty/internal/get/name/{name}` | `ADMIN`, `STUDENT` | Resolve faculty ID from name. |
| `GET` | `/faculty/exists/{id}` | `ADMIN` | Validate that a faculty ID exists. |
| `DELETE` | `/faculty/delete/{name}` | `ADMIN` | Delete a faculty by name. |
| `POST` | `/specialization/create` | `ADMIN` | Create a specialization under a faculty. |
| `GET` | `/specialization/get` | Authenticated | List specializations. |
| `GET` | `/specialization/get/{specializationName}` | Authenticated | Get a specialization by name. |
| `GET` | `/specialization/faculty/get/{facultyName}` | Authenticated | List specializations for a faculty. |
| `GET` | `/specialization/admin/get/{id}` | `ADMIN` | Get a specialization by ID. |
| `GET` | `/specialization/internal/get/id/{id}` | Authenticated | Resolve specialization name from ID. |
| `GET` | `/specialization/internal/get/name/{name}` | `ADMIN`, `STUDENT` | Resolve specialization ID from name. |
| `POST` | `/specialization/validate?specializationName=…&facultyName=…` | `ADMIN` | Validate specialization/faculty membership. |
| `POST` | `/specialization/validate/faculty-specialization` | `ADMIN` | Validate a faculty and specialization pair (Profile integration). |
| `DELETE` | `/specialization/delete/{name}` | `ADMIN` | Delete a specialization by name. |
| `POST` | `/subject/create` | `ADMIN` | Create a subject. |
| `GET` | `/subject/get` | Authenticated | List subjects. |
| `GET` | `/subject/get/{subjectName}` | Authenticated | Get a subject by name. |
| `GET` | `/subject/specialization/get/{specializationName}` | Authenticated | List subjects for a specialization. |
| `GET` | `/subject/available` | `STUDENT` | List subjects for the current student's specialization and year. |
| `GET` | `/subject/internal/get/id/{id}` | Authenticated | Resolve subject name from ID. |
| `GET` | `/subject/internal/get/name/{name}` | Authenticated | Resolve subject ID from name. |
| `POST` | `/subject/validate?subjectName=…&specializationName=…` | `ADMIN` | Validate subject/specialization membership. |
| `DELETE` | `/subject/delete/{name}` | `ADMIN` | Delete a subject by name. |

## Data Model & Messaging / Integration Contracts

**Database entities:**

| Entity | Owned fields and relationships |
|---|---|
| `Faculty` | `id`, unique `name`; one-to-many specializations. |
| `Specialization` | `id`, unique `name`, owning `faculty`; one-to-many subjects. |
| `Subject` | `id`, unique `name`, owning `specialization`, `year`. |

**Feign client:** `ProfileClient` calls `GET /api/profiles/academic-info` to obtain the current student's specialization and year for available-subject lookup. The Feign interceptor forwards inbound `Authorization` when available. There are no Kafka contracts in this module.

## Running & Testing Locally

Run from the repository root. Config Server supplies the port, PostgreSQL datasource settings, and JWT properties. The Academic database is `academy_db` in the local Compose setup; Profile and Eureka are needed for integrated lookup flows.

```bash
./mvnw -pl academic-service spring-boot:run
./mvnw -pl academic-service test
```

Set `SPRING_CLOUD_CONFIG_URI` (defaults to `http://localhost:8071`), `SPRING_DATASOURCE_URL` and configured PostgreSQL credentials, `JWT_SECRET_KEY` (Base64-encoded and shared with Identity), and `EUREKA_CLIENT_SERVICEURL_DEFAULTZONE` (local default `http://localhost:8761/eureka/`). On Windows, use the `mvnw.cmd` wrapper.