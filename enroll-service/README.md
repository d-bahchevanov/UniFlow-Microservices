# Enrollment Service

**Default port: `9000`** (shared [`enrollment.yml`](https://github.com/d-bahchevanov/uniflow-config/blob/main/enrollment.yml); the module's [`application.yml`](src/main/resources/application.yml) imports Config Server). Enrollment owns student-to-subject enrollment records and their approval, grading, and completion state. It uses Profile to identify students and professors and Academic to resolve catalog records and available subjects.

## Architecture & Dependencies

- Spring Boot Web, Spring Security, Bean Validation, Spring Data JPA, PostgreSQL, JJWT, Actuator, Config Client, and Eureka Client.
- Spring Cloud OpenFeign calls Profile and Academic; inbound `Authorization` is forwarded when present.
- Upstream: Profile Service and Academic Service. Downstream: none declared. No Kafka producer or consumer is declared.

## REST API Endpoints

All paths are service-local. Through Gateway, prefix them with `/uniflow/enroll`. All endpoints require a valid authenticated request plus the role shown.

| Method | Path | Required Role / Auth | Description |
|---|---|---|---|
| `POST` | `/enrollment/enroll` | `STUDENT` | Create the current student's enrollment (`201 Created`). |
| `GET` | `/enrollment/student/enrollments?studentId=…` | `ADMIN` | List enrollments for a student. |
| `GET` | `/enrollment/subject/enrollments?subjectName=…` | `ADMIN` | List enrollments for a subject. |
| `PUT` | `/enrollment/approve?enrollmentId=…` | `PROFESSOR` | Approve a pending enrollment in the professor's faculty. |
| `PUT` | `/enrollment/reject?enrollmentId=…` | `PROFESSOR` | Reject a pending enrollment in the professor's faculty. |
| `PUT` | `/enrollment/add/points?enrollmentId=…&points=…` | `PROFESSOR` | Add points to an enrollment in the professor's faculty. |
| `PUT` | `/enrollment/finish?enrollmentId=…` | `PROFESSOR` | Complete an approved enrollment in the professor's faculty. |
| `GET` | `/subjects/available` | `STUDENT` | List subjects available to the current student. |

## Data Model & Messaging / Integration Contracts

**Database entity:** `Enrollment` owns `id`, `studentId`, `facultyId`, `specializationId`, `subjectId`, `year`, `points`, and `status`. The entity has a unique constraint on `(studentId, subjectId)`. Status values are `PENDING`, `APPROVED`, `REJECTED`, `COMPLETED`, and `FAILED`.

**Feign clients:**

- `ProfileClient`: `GET /api/profiles/me` for the current student's profile and `GET /api/profiles/me/faculty-context` for the professor's faculty.
- `AcademyClient`: gets available subjects and resolves faculty, specialization, and subject IDs/names through Academic's internal endpoints.
- Both clients forward inbound `Authorization` when the request context contains it. No Kafka contract is declared.

## Running & Testing Locally

Run from the repository root. Start Config Server, Eureka, PostgreSQL, and the Profile and Academic services for integrated workflows. The local Compose database is `enroll_db`; port and datasource settings are supplied centrally.

```bash
./mvnw -pl enroll-service spring-boot:run
./mvnw -pl enroll-service test
```

Set `SPRING_CLOUD_CONFIG_URI` (defaults to `http://localhost:8071`), `SPRING_DATASOURCE_URL` and configured PostgreSQL credentials, `JWT_SECRET_KEY` (Base64-encoded and shared with Identity), and `EUREKA_CLIENT_SERVICEURL_DEFAULTZONE` (local default `http://localhost:8761/eureka/`). On Windows, use the `mvnw.cmd` wrapper.