# UniFlow Microservices

UniFlow is a Spring-based backend for university account, profile, academic-catalog, and enrollment workflows. The repository is a Maven multi-module project with four domain services and three supporting services: a Config Server, Eureka service registry, and API Gateway.

> **Configuration note:** Most runtime settings are fetched from the Git-backed [UniFlow configuration repository](https://github.com/d-bahchevanov/uniflow-config) at its `main` branch. This repository contains the Config Server pointer and Docker Compose settings, but not all service-specific configuration. The README distinguishes values found here from those provided by the external configuration repository.

## Project Overview & Key Capabilities

UniFlow provides backend building blocks for academic administration:

- **Identity and authentication:** user records, BCrypt password storage, login, signed JWT issuance, account updates, and administrative account management.
- **Profiles:** student, professor, and administrator profiles, including academic affiliations and student year of study.
- **Academic catalog:** faculties, specializations, and subjects, with checks that a specialization belongs to a faculty and a subject belongs to a specialization.
- **Enrollment:** student enrollment requests, professor approval or rejection, points, and completion/failure outcomes.
- **Cross-service workflows:** synchronous HTTP calls through Spring Cloud OpenFeign and asynchronous identity-to-profile events through Kafka.

Architecture highlights:

- **Database per domain service:** Identity, Profile, Academic, and Enrollment each use a dedicated PostgreSQL database. Cross-service IDs are stored as scalar fields; services do not share database tables or cross-database foreign keys.
- **Centralized configuration:** Spring Cloud Config Server reads service configuration from a Git repository.
- **Service discovery and routing:** Eureka registers services; Spring Cloud Gateway routes client requests to services by discovery ID.
- **Stateless JWT security:** requests are authenticated with bearer tokens; services validate tokens locally and do not use HTTP sessions.
- **Mixed communication patterns:** OpenFeign carries synchronous request/response calls; Kafka carries user-created, user-updated, and user-deleted events from Identity to Profile.

Account creation through `POST /api/users/create` is admin-only in the route security configuration; there is no anonymous user-registration endpoint. Account creation is followed asynchronously by profile provisioning through Kafka.

## Technology Stack

Versions below are taken from the root/module POMs, Maven Wrapper configuration, Docker files, or Maven's resolved dependency graph. “Resolved” means the POM inherits the version from the Spring Boot or Spring Cloud BOM rather than declaring it directly.

| Layer | Technology |
|---|---|
| Language | Java 21 |
| Frameworks | Spring Boot 3.2.x; Spring Cloud 2023.0.x |
| API and configuration | Spring Cloud Gateway 4.1.x; Config Server 4.1.x |
| Service communication | Spring Cloud OpenFeign 4.1.x |
| Security | Spring Security 6.2.x; JWT (JJWT 0.12.x) |
| Persistence | PostgreSQL 15; Spring Data JPA 3.2.x |
| Build and containers | Maven Wrapper 3.9.x; Docker Compose (version unpinned) |

The main libraries and frameworks are Spring Boot Web, Actuator, Data JPA, Security, Validation, Spring Cloud Config, Eureka, Gateway and OpenFeign, JJWT, PostgreSQL, Kafka, and Lombok. Services are packaged and tested with Maven; Jib is configured for container-image builds.

## System Architecture

```mermaid
flowchart TD
    subgraph Edge["Edge"]
        direction LR
        Client["External Client"] -->|"HTTP"| Gateway["gateway-server :8072"]
    end

    subgraph Services["Microservices"]
        direction LR
        Identity["Identity Service<br/>identity-service :8080"]
        Enrollment["Enrollment Service<br/>enroll-service :9000"]
        Profile["Profile Service<br/>profile-service :8081"]
        Academic["Academic Service<br/>academic-service :8090"]
    end

    subgraph DataLayer["Data Layer"]
        direction LR
        IdentityDB[("identity_db<br/>PostgreSQL")]
        EnrollDB[("enroll_db<br/>PostgreSQL")]
        ProfileDB[("profile_db<br/>PostgreSQL")]
        AcademyDB[("academy_db<br/>PostgreSQL")]
    end

    subgraph Platform["Platform Config"]
        direction LR
        Config["Config Server<br/>configserver :8071<br/>Git-backed config for services"]
        Eureka["Eureka Registry<br/>eurekaserver :8761"]
        Kafka["Kafka Broker<br/>:29092 internal / :9092 host"]
    end

    Gateway -->|"Route"| Identity
    Gateway -->|"Route"| Enrollment
    Gateway -->|"Route"| Profile
    Gateway -->|"Route"| Academic
    Gateway -.->|"Service discovery"| Eureka

    Enrollment -->|"Feign: Get Profile"| Profile
    Enrollment -->|"Feign: Get Subjects and Catalog IDs"| Academic
    Academic -->|"Feign: Get Student Academic Info"| Profile
    Profile -->|"Feign: Resolve or Validate Academic Data"| Academic

    Identity -->|"Kafka: User lifecycle events"| Kafka
    Kafka -->|"Profile provisioning"| Profile

    Identity --> IdentityDB
    Enrollment --> EnrollDB
    Profile --> ProfileDB
    Academic --> AcademyDB

```

The route prefixes are rewritten by the Gateway before forwarding. For example, `/uniflow/identity/api/users/auth/login` is forwarded to Identity as `/api/users/auth/login`. The Gateway routes through Eureka; its current Enrollment route uses `lb://ENROLL`, while the service's configured application name is `enrollment`—verify that the registry resolves this ID in the target environment.

### Service Catalog

Ports reflect the checked-in Compose mappings and, where inspected, the linked Config Server repository. Only Gateway is published on all host interfaces; the other published service, platform, database, and Kafka ports bind to loopback for local development. Identity has a pre-existing module README; it is marked legacy because some documented endpoints differ from the current controllers. No other module READMEs were created or updated; links below point to existing files.

| Service | Port | Database | Core Responsibility | Inter-Service Dependencies | Documentation |
|---|---:|---|---|---|---|
| `identity-service` (`identity`) | 8080 | `identity_db` | User accounts, BCrypt credentials, login/JWT issuance, account maintenance | Publishes identity events consumed by Profile; Eureka client | [Legacy README](./identity-service/README.md) · [POM](./identity-service/pom.xml) |
| `profile-service` (`profile`) | 8081 | `profile_db` | Profiles and academic profile information | Consumes Identity Kafka events; Feign to Academic | [Module](./profile-service/) · [POM](./profile-service/pom.xml) |
| `academic-service` (`academic`) | 8090 | `academy_db` | Faculties, specializations, subjects, and academic validation | Feign to Profile; Eureka client | [Module](./academic-service/) · [POM](./academic-service/pom.xml) |
| `enroll-service` (`enrollment`) | 9000 | `enroll_db` | Enrollment lifecycle, points, and student/professor operations | Feign to Profile and Academic; Eureka client | [Module](./enroll-service/) · [POM](./enroll-service/pom.xml) |
| `gatewayserver` (`gateway-server`) | 8072 | — | External HTTP routes, JWT gateway filter, service discovery routing | Eureka client; routes to Identity, Profile, Academic, Enrollment | [Module](./gatewayserver/) · [POM](./gatewayserver/pom.xml) |
| `eurekaserver` (`eurekaserver`) | 8761 | — | Service registry and discovery dashboard | Config Client; receives registrations from services | [Module](./eurekaserver/) · [POM](./eurekaserver/pom.xml) |
| `configserver` (`configserver`) | 8071 | — | Serves centralized configuration from Git | Git repository `d-bahchevanov/uniflow-config`, branch `main` | [Module](./configserver/) · [POM](./configserver/pom.xml) |

### JWT Authentication and Authorization

Identity login verifies the BCrypt-encoded password and issues a signed JWT containing the username as its subject and `userId` and `role` claims ([login implementation](identity-service/src/main/java/com/uniflow/identity/services/impl/UserServiceImpl.java), [Identity JWT service](identity-service/src/main/java/com/uniflow/identity/security/jwt/service/JwtService.java)); the issuer defaults to `uniflow-identity-service` ([JWT properties](identity-service/src/main/java/com/uniflow/identity/security/jwt/JwtProperties.java)). The linked [Identity configuration](https://github.com/d-bahchevanov/uniflow-config/blob/main/identity.yml) sets the token lifetime to 3,000,000 ms (50 minutes) and reads the signing key from `JWT_SECRET_KEY`. The application code Base64-decodes that key, and [Compose passes the variable to services](docker/common-config.yml); the deployed value and its consistency across runtime services cannot be verified from this repository.

Services use stateless Spring Security filter chains. The Gateway validates a presented bearer JWT, strips client-supplied `X-User-*` and `X-Username` headers, and forwards the original `Authorization` header without adding derived identity headers. Every backend independently validates the token; the Feign `RequestInterceptor` in Academic, Enrollment, and Profile copies the inbound `Authorization` header to synchronous downstream requests.

Roles found in the code are `STUDENT`, `PROFESSOR`, and `ADMIN`; Identity additionally defines `NON_ALIGNED`. Identity explicitly permits `/api/users/auth/login`; other Identity routes and all routes in the domain services require authentication. The four servlet services enable `@EnableMethodSecurity`; Identity and Profile load current authorities from their local user/profile stores, while Academic and Enrollment derive role authorities from the validated JWT.

Academic route matchers now align with catalog mutation and admin lookup paths. Student access is limited to the Academic name lookups needed by enrollment; Profile roster searches are limited to `ADMIN` and `PROFESSOR`. Professor enrollment mutations require the authenticated Professor's faculty ID to match `Enrollment.facultyId`; subject-specific instructor assignment is not represented in the current data model. Academic and Enrollment continue trusting the signed role claim until token expiry, so immediate role revocation requires a future denylist or token-introspection mechanism.

```mermaid
sequenceDiagram
    actor Client
    participant Gateway as API Gateway
    participant Identity as Identity Service
    participant IdentityDB as identity_db
    participant Profile as Profile Service
    participant ProfileFilter as Profile JwtAuthorizationFilter
    participant Feign as Profile FeignConfig
    participant Academic as Academic Service

    Client->>Gateway: POST /uniflow/identity/api/users/auth/login (no bearer token)
    Gateway->>Identity: Rewrite prefix and route to /api/users/auth/login
    Identity->>IdentityDB: Find username and verify BCrypt password
    IdentityDB-->>Identity: User and role
    Identity-->>Gateway: 202 Accepted with signed JWT
    Gateway-->>Client: Login response containing token

    Client->>Gateway: GET /uniflow/profile/api/profiles/me<br/>Authorization: Bearer token
    Gateway->>Gateway: Validate JWT signature and issuer, then strip untrusted identity headers
    Gateway->>Profile: Route to /api/profiles/me
    Profile->>ProfileFilter: Process request
    ProfileFilter->>ProfileFilter: Validate token and establish stateless authentication
    Profile->>Feign: Request academic names for profile IDs
    Feign->>Feign: Copy inbound Authorization header
    Feign->>Academic: GET /faculty/internal/get/id/{id}<br/>Authorization: Bearer token
    Academic->>Academic: JwtAuthorizationFilter validates token and role
    Academic-->>Feign: Faculty name
    Feign-->>Profile: Faculty name
    Profile-->>Gateway: Profile response
    Gateway-->>Client: HTTP response
```

The [Gateway filter](gatewayserver/src/main/java/com/example/gatewayserver/security/filter/JwtGatewayFilter.java) continues with a sanitized request when no Bearer token is presented. If a Bearer token is present but invalid, it returns `401 Unauthorized` without forwarding the request.

Authentication is enforced again downstream: the [Identity security chain](identity-service/src/main/java/com/uniflow/identity/security/config/SecurityFilterChainConfig.java) permits login and requires authentication for other routes, while the [Profile](profile-service/src/main/java/com/uniflow/profileservice/security/config/SecurityFilterChainConfig.java), [Academic](academic-service/src/main/java/com/uniflow/academicservice/security/config/SecurityFilterChainConfig.java), and [Enrollment](enroll-service/src/main/java/com/uniflow/enrollservice/security/config/SecurityFilterChainConfig.java) chains require authentication by default. Their JWT filters independently validate presented tokens ([Identity](identity-service/src/main/java/com/uniflow/identity/security/filter/JwtAuthenticationFilter.java), [Profile](profile-service/src/main/java/com/uniflow/profileservice/security/filter/JwtAuthorizationFilter.java), [Academic](academic-service/src/main/java/com/uniflow/academicservice/security/filter/JwtAuthorizationFilter.java), [Enrollment](enroll-service/src/main/java/com/uniflow/enrollservice/security/filter/JwtAuthorizationFilter.java)). Thus, a missing token can pass the Gateway filter but cannot access protected backend routes.

### Core Cross-Service Business Flows

#### Student enrollment

`POST /enrollment/enroll` creates a `PENDING` enrollment for the authenticated student's profile and current year. The service first obtains available subjects; Academic queries Profile for the student's specialization/year, and Profile calls Academic to resolve the specialization name. Enrollment then loads the student's profile, resolves IDs in Academic, checks for a duplicate, and persists the enrollment in `enroll_db`. Professor approval, rejection, points, and completion mutations require the authenticated Professor's faculty ID to match the enrollment's `facultyId`; the current model has no instructor-to-subject assignment. Completing an approved enrollment yields `COMPLETED` at 50 or more points and `FAILED` below 50 (the points total must not exceed 100). The current points update rejects totals above 100 but does not reject negative values. The service duplicate check includes student, subject, and year, but the entity's database unique constraint covers only student and subject, so the database constraint is stricter.

```mermaid
sequenceDiagram
    actor Student as Student client
    participant Gateway as API Gateway
    participant Enrollment as Enrollment Service
    participant EnrollDB as enroll_db
    participant Academic as Academic Service
    participant Profile as Profile Service
    participant ProfileDB as profile_db
    participant AcademyDB as academy_db

    Student->>Gateway: POST /uniflow/enroll/enrollment/enroll<br/>Authorization: Bearer token
    Gateway->>Enrollment: Rewrite and route to /enrollment/enroll
    Enrollment->>Enrollment: JwtAuthorizationFilter validates STUDENT token
    Enrollment->>Academic: Feign GET /subject/available<br/>(Authorization forwarded)
    Academic->>Profile: Feign GET /api/profiles/academic-info<br/>(Authorization forwarded)
    Profile->>ProfileDB: Load current profile by token username
    Profile->>Academic: Feign GET /specialization/internal/get/id/{id}
    Academic->>AcademyDB: Resolve specialization ID to name
    AcademyDB-->>Academic: Specialization name
    Academic-->>Profile: Specialization name
    Profile-->>Academic: Specialization name and year of study
    Academic->>AcademyDB: Query subjects for specialization ID and year
    AcademyDB-->>Academic: Available subject names and IDs
    Academic-->>Enrollment: Available subjects
    Enrollment->>Profile: Feign GET /api/profiles/me<br/>(Authorization forwarded)
    Profile->>ProfileDB: Load student profile
    Profile-->>Enrollment: Student ID, faculty, specialization, year
    Enrollment->>Academic: Feign lookup subject, faculty, and specialization IDs
    Academic->>AcademyDB: Resolve catalog names to IDs
    AcademyDB-->>Academic: Academic IDs
    Academic-->>Enrollment: Subject/faculty/specialization IDs
    Enrollment->>EnrollDB: Check duplicate and save PENDING enrollment
    EnrollDB-->>Enrollment: Persisted enrollment
    Enrollment-->>Gateway: 201 Created with enrollment response
    Gateway-->>Student: Enrollment response
```

The Enrollment Feign specialization-name lookup uses `/specialization/internal/get/name/{name}`, matching the Academic controller route.

#### Account creation and asynchronous profile provisioning

An administrator creates an account through Identity. Identity saves it and publishes `user-created`; Profile consumes that event and persists a profile. Since Kafka delivery is asynchronous, a successful account-creation response can arrive before the profile is available.

```mermaid
sequenceDiagram
    actor Admin as Administrator
    participant Gateway as API Gateway
    participant Identity as Identity Service
    participant IdentityDB as identity_db
    participant Kafka as Kafka topic user-created
    participant Profile as Profile Service consumer
    participant ProfileDB as profile_db

    Admin->>Gateway: POST /uniflow/identity/api/users/create<br/>Authorization: Bearer ADMIN token
    Gateway->>Identity: Route to /api/users/create
    Identity->>IdentityDB: BCrypt-encode password and save User
    IdentityDB-->>Identity: New user ID
    Identity->>Kafka: Publish user-created event (user ID, name, username, email, role)
    Identity-->>Gateway: 201 Created
    Gateway-->>Admin: User response
    Kafka-->>Profile: Consume event as profile-group
    Profile->>ProfileDB: Create Profile linked by userId
    ProfileDB-->>Profile: Profile persisted
```

## Data Architecture & Domain Model

Each business service owns its schema and persistence lifecycle. The academic service owns the internal faculty → specialization → subject relationships. Profile stores `facultyId` and `specializationId`; Enrollment stores `studentId`, `facultyId`, `specializationId`, and `subjectId`. These cross-service links are ID values resolved through service APIs, not JPA relationships or database foreign keys.

```mermaid
erDiagram
    USER {
        Long id PK
        String username
        String email
        String password
        String role
        String firstName
        String lastName
    }
    PROFILE {
        Long id PK
        Long userId "logical link to USER.id"
        String username
        String role
        Long facultyId "logical link to FACULTY.id"
        Long specializationId "logical link to SPECIALIZATION.id"
        int yearOfStudy
        String academicTitle
    }
    FACULTY {
        Long id PK
        String name
    }
    SPECIALIZATION {
        Long id PK
        String name
        Long faculty_id FK
    }
    SUBJECT {
        Long id PK
        String name
        Long specialization_id FK
        int year
    }
    ENROLLMENT {
        Long id PK
        Long studentId "logical link to USER.id"
        Long facultyId "logical link to FACULTY.id"
        Long specializationId "logical link to SPECIALIZATION.id"
        Long subjectId "logical link to SUBJECT.id"
        int year
        int points
        String status
    }

    FACULTY ||--o{ SPECIALIZATION : contains
    SPECIALIZATION ||--o{ SUBJECT : contains
    USER ||..o| PROFILE : "userId logical link"
    USER ||..o{ ENROLLMENT : "studentId logical link"
    FACULTY ||..o{ PROFILE : "facultyId logical link"
    SPECIALIZATION ||..o{ PROFILE : "specializationId logical link"
    SUBJECT ||..o{ ENROLLMENT : "subjectId logical link"
    FACULTY ||..o{ ENROLLMENT : "facultyId logical link"
    SPECIALIZATION ||..o{ ENROLLMENT : "specializationId logical link"
```

The solid relationships are local to the Academic database. Dashed relationships represent logical cross-service identifiers only. `USER` and `PROFILE` are stored in separate databases; the `userId` value is synchronized from Identity events.

## Centralized Configuration & Error Handling

### Configuration

- `configserver/src/main/resources/application.yml` activates the Config Server `git` profile, clones `https://github.com/d-bahchevanov/uniflow-config.git`, uses label `main`, and starts on port `8071`.
- The Config Server is annotated with `@EnableConfigServer`. Service `application.yml` files set `spring.application.name` and import `optional:configserver:${SPRING_CLOUD_CONFIG_URI:http://localhost:8071}`.
- Compose overrides the Config Server URL to `http://configserver-ms:8071`, sets the active profile to `default`, and configures Eureka and Kafka bootstrap addresses for the Compose network.
- The linked configuration repository supplies service-specific ports, datasource properties, Eureka settings, and JWT settings. For example, Identity uses `identity.yml`; the repository's common `application.yml` exposes Actuator health/info/metrics/refresh and sets logging levels.
- Config Server's local YAML enables Git clone-on-start, force-pull, a five-second Git timeout, and readiness/liveness health probes. It exposes all Actuator endpoints in its local config; secure or restrict management endpoints before production use.
- `SPRING_CLOUD_CONFIG_URI` defaults to localhost for local runs. Ensure the external Git repository is reachable when starting the Config Server; an `optional:` import alone does not supply the missing runtime settings.

The Config Server's standard lookup URL is `http://localhost:8071/{application}/{profile}`; for example, `http://localhost:8071/identity/default`. In Compose, use the internal host `configserver-ms` from application containers.

### Error responses

The custom exception handlers in Identity, Profile, and Academic return JSON with this shape:

```json
{
  "message": "Human-readable description",
  "timestamp": "2026-01-01T12:00:00"
}
```

| Service | HTTP status | Handled domain exceptions |
|---|---:|---|
| Identity | 400 Bad Request | `ExistingEmailException`, `ExistingUsernameException`, `WrongPasswordException`, `SamePasswordException` |
| Identity | 404 Not Found | `UserNotFoundException` |
| Profile | 400 Bad Request | `ProfileAlreadyExistException` |
| Profile | 403 Forbidden | `AccessDeniedException` |
| Profile | 404 Not Found | `ProfileNotFoundException` |
| Academic | 400 Bad Request | Faculty/specialization/subject already exists; specialization/faculty or subject/specialization mismatch |
| Academic | 404 Not Found | Faculty, specialization, or subject not found |
| Enrollment | No custom global mapping found | Enrollment domain exceptions do not have a `GlobalExceptionHandler` in this module |

These are the mappings implemented by the custom `@RestControllerAdvice` classes; framework-generated validation, authentication, and unhandled errors may use different response shapes.

## API Surface Overview

Paths below are the service-local paths. Through the Gateway, prefix them with `/uniflow/identity`, `/uniflow/profile`, `/uniflow/academic`, or `/uniflow/enroll`; Gateway strips that prefix before forwarding. `Authenticated` means the HTTP filter chain requires a valid JWT. Role restrictions are enforced by URL matchers and active method-level authorization where annotated.

### Identity (`identity-service`, base path `/api/users`)

| Method | Path | Purpose | Required access |
|---|---|---|---|
| `POST` | `/api/users/auth/login` | Verify credentials and issue JWT (`202 Accepted`) | Public |
| `POST` | `/api/users/create` | Create account (`201 Created`) | `ADMIN` |
| `PUT` | `/api/users/me/update` | Update authenticated user's name, password, or phone | Authenticated |
| `GET` | `/api/users/get/id/{id}` | Get account summary by ID | `ADMIN` |
| `GET` | `/api/users/get/username/{username}` | Get account summary by username | `ADMIN` |
| `GET` | `/api/users/list` | List account summaries | `ADMIN` |
| `DELETE` | `/api/users/delete/id/{id}` | Delete account by ID; publishes profile deletion event | `ADMIN` |
| `DELETE` | `/api/users/delete/username/{username}` | Delete account by username; publishes profile deletion event | `ADMIN` |

### Profile (`profile-service`, base path `/api/profiles`)

| Method | Path | Purpose | Required access |
|---|---|---|---|
| `GET` | `/api/profiles/me` | View the authenticated user's profile | Authenticated |
| `GET` | `/api/profiles/me/faculty-context` | Return only the authenticated Professor's faculty ID for Enroll authorization | `PROFESSOR` |
| `GET` | `/api/profiles/profile/{username}` | View profile by username | `ADMIN` |
| `GET` | `/api/profiles/search/student` | Search student profiles by first and last name; request body is `ProfileRequestDto` | `ADMIN`, `PROFESSOR` |
| `GET` | `/api/profiles/search/professor` | Search professor profiles by first and last name; request body is `ProfileRequestDto` | `ADMIN`, `PROFESSOR` |
| `PUT` | `/api/profiles/profile/update/{username}` | Admin profile/academic affiliation update | `ADMIN` |
| `DELETE` | `/api/profiles/delete/{id}` | Delete profile by user ID | `ADMIN` |
| `GET` | `/api/profiles/academic-info` | Return current student's specialization and year for Academic | Authenticated; internal Feign use |

### Academic (`academic-service`)

| Method | Path | Purpose | Required access |
|---|---|---|---|
| `POST` | `/faculty/create` | Create faculty | Authenticated; `ADMIN` declared and matched |
| `GET` | `/faculty/get` | List faculties and specializations | Authenticated |
| `GET` | `/faculty/get/{name}` | Get faculty by name | Authenticated |
| `GET` | `/faculty/admin/get/{id}` | Get faculty by ID | `ADMIN` |
| `DELETE` | `/faculty/delete/{name}` | Delete faculty | `ADMIN` |
| `GET` | `/faculty/exists/{id}` | Validate faculty ID | `ADMIN` |
| `GET` | `/faculty/internal/get/id/{id}` | Resolve faculty name from ID | Authenticated; Feign lookup |
| `GET` | `/faculty/internal/get/name/{name}` | Resolve faculty ID from name for enrollment | `ADMIN`, `STUDENT` |
| `POST` | `/specialization/create` | Create specialization under faculty | Authenticated; `ADMIN` declared and matched |
| `GET` | `/specialization/get` | List specializations | Authenticated |
| `GET` | `/specialization/get/{specializationName}` | Get specialization by name | Authenticated |
| `GET` | `/specialization/faculty/get/{facultyName}` | List specializations for faculty | Authenticated |
| `GET` | `/specialization/admin/get/{id}` | Get specialization by ID | `ADMIN` |
| `DELETE` | `/specialization/delete/{name}` | Delete specialization | `ADMIN` |
| `POST` | `/specialization/validate?specializationName=…&facultyName=…` | Validate specialization/faculty membership | Authenticated; `ADMIN` declared and matched |
| `POST` | `/specialization/validate/faculty-specialization` | Validate faculty and specialization IDs | `ADMIN`; Profile Feign use |
| `GET` | `/specialization/internal/get/id/{id}` | Resolve specialization name from ID | Authenticated; Feign lookup |
| `GET` | `/specialization/internal/get/name/{name}` | Resolve specialization ID from name for enrollment | `ADMIN`, `STUDENT` |
| `POST` | `/subject/create` | Create subject | Authenticated; `ADMIN` declared and matched |
| `GET` | `/subject/get` | List subjects | Authenticated |
| `GET` | `/subject/get/{subjectName}` | Get subject by name | Authenticated |
| `GET` | `/subject/specialization/get/{specializationName}` | List subjects for specialization | Authenticated |
| `DELETE` | `/subject/delete/{name}` | Delete subject | `ADMIN` |
| `POST` | `/subject/validate?subjectName=…&specializationName=…` | Validate subject/specialization membership | Authenticated; `ADMIN` declared and matched |
| `GET` | `/subject/available` | Return subjects for current student's specialization/year | Authenticated; `STUDENT` declared; Feign use |
| `GET` | `/subject/internal/get/id/{id}` | Resolve subject name from ID | Authenticated; Feign lookup |
| `GET` | `/subject/internal/get/name/{name}` | Resolve subject ID from name | Authenticated; Feign lookup |

### Enrollment (`enroll-service`)

| Method | Path | Purpose | Required access |
|---|---|---|---|
| `POST` | `/enrollment/enroll` | Create current student's enrollment (`201 Created`) | `STUDENT` |
| `GET` | `/enrollment/student/enrollments?studentId=…` | List student enrollments except `PENDING` and `REJECTED` | `ADMIN` |
| `GET` | `/enrollment/subject/enrollments?subjectName=…` | List subject enrollments except `PENDING` and `REJECTED` | `ADMIN` |
| `PUT` | `/enrollment/approve?enrollmentId=…` | Approve pending enrollment within the Professor's faculty | `PROFESSOR` |
| `PUT` | `/enrollment/reject?enrollmentId=…` | Reject pending enrollment within the Professor's faculty | `PROFESSOR` |
| `PUT` | `/enrollment/add/points?enrollmentId=…&points=…` | Add points within the Professor's faculty; rejects `PENDING`/`REJECTED` and totals above 100 | `PROFESSOR` |
| `PUT` | `/enrollment/finish?enrollmentId=…` | Finish approved enrollment within the Professor's faculty; threshold is 50 points | `PROFESSOR` |
| `GET` | `/subjects/available` | Return available subjects | `STUDENT` |

## Repository Structure

```text
.
├── pom.xml                         # Maven parent/aggregator
├── mvnw, mvnw.cmd                  # Maven Wrapper launchers
├── .mvn/wrapper/                   # Maven Wrapper configuration
├── academic-service/
│   ├── pom.xml
│   └── src/{main,test}/            # Academic REST, JPA, security, Feign, tests
├── configserver/
│   ├── pom.xml
│   └── src/{main,test}/            # Git-backed Spring Cloud Config Server
├── docker/
│   ├── common-config.yml
│   ├── docker-compose.yml          # Service containers / published images
│   └── docker-compose-db.yml       # PostgreSQL databases and Kafka
├── enroll-service/
│   ├── pom.xml
│   └── src/{main,test}/            # Enrollment REST, JPA, security, Feign, tests
├── eurekaserver/
│   ├── pom.xml
│   └── src/{main,test}/            # Eureka server
├── gatewayserver/
│   ├── pom.xml
│   └── src/{main,test}/            # Gateway routes and JWT filter
├── identity-service/
│   ├── Dockerfile
│   ├── pom.xml
│   ├── README.md                   # Pre-existing legacy documentation; endpoint list is stale
│   └── src/{main,test}/            # Identity REST, JPA, JWT, Kafka producer, tests
└── profile-service/
    ├── pom.xml
    └── src/{main,test}/            # Profile REST, JPA, Kafka consumer, Feign, tests
```

The service source packages are organized by controllers, services, repositories, models/entities, DTOs, security, clients, and exceptions where applicable. Infrastructure modules have simpler application packages. The only module-level README is the pre-existing Identity document; the root guide reflects current source, not its outdated endpoint list.

## Local Setup, Configuration & Running

### Prerequisites

| Requirement | Version / detail |
|---|---|
| JDK | Java 21; the project does not pin a JDK patch release |
| Maven | Use the included wrapper; it downloads Maven 3.9.12. No system Maven installation is needed for wrapper commands. |
| PostgreSQL | PostgreSQL 15 when running a local instance; alternatively use the supplied Docker Compose database services. |
| Docker | Docker Engine and Docker Compose v2/plugin for the supplied Compose files; the repository does not pin a Docker Engine/Compose version. |
| Kafka | The database Compose file starts a single-node Kafka broker; no separate local install is necessary. |
| Config repository | Network access to the Config Server's Git URI and selected `main` branch. |

### Environment variables and credentials

Set these in the shell that starts Compose or the Java processes. Do not commit real credentials or use the examples outside local development.

| Variable | Used by | Local value / behavior |
|---|---|---|
| `SPRING_CLOUD_CONFIG_URI` | All Config Clients | Defaults in service YAML to `http://localhost:8071`; Compose uses `http://configserver-ms:8071`. |
| `SPRING_PROFILES_ACTIVE` | Compose Config Clients | Compose sets `default`; Config Server itself activates `git` in its YAML. |
| `SPRING_CONFIG_IMPORT` | Compose Config Clients | `optional:configserver:http://configserver-ms:8071/` in Compose. |
| `SPRING_CLOUD_CONFIG_ALLOW_OVERRIDE` | Compose Config Clients | Compose sets `true`. |
| `SPRING_CLOUD_CONFIG_OVERRIDE_SYSTEM_PROPERTIES` | Compose Config Clients | Compose sets `false`. |
| `EUREKA_CLIENT_SERVICEURL_DEFAULTZONE` | Eureka clients | Compose sets `http://eurekaserver-ms:8761/eureka/`; the external configs default to localhost for host runs. |
| `KAFKA_BOOTSTRAP_SERVERS`, `SPRING_KAFKA_BOOTSTRAP_SERVERS` | Identity/Profile and Compose | Compose sets both to `kafka:29092`; host processes use `localhost:9092`. |
| `JWT_SECRET_KEY` | All application containers / JWT config | Supply the same Base64-encoded random key to all services. Generate a fresh 32-byte key for local use; never use a checked-in or shared production secret. |
| `APP_ADMIN_USERNAME` | Identity bootstrap seeder | Optional; Compose passes it to Identity. Example: `uniflow-admin`. |
| `APP_ADMIN_PASSWORD` | Identity bootstrap seeder | Optional; if username/password are blank the seeder does nothing. Use a unique local password. |
| `GITHUB_TOKEN` | Config Server Compose container | Compose passes this value through. The configured repository is public; use a token only if required by your access environment, and do not commit it. |
| `SPRING_CLOUD_CONFIG_SERVER_GIT_DEFAULT_LABEL` | Config Server Compose container | `main`. |
| `SPRING_CLOUD_CONFIG_SERVER_OVERRIDES_ALLOW_OVERRIDE` | Config Server Compose container | `true`. |
| `SPRING_APPLICATION_NAME` | Service containers | Compose sets `identity`, `profile`, `academic`, `enrollment`, `eurekaserver`, or `gateway-server` as appropriate. |
| `DB_HOST` | Domain service containers | Compose sets `identity_postgres`, `profile-db`, `academy_postgres`, or `enroll_postgres`. |
| `SPRING_DATASOURCE_URL` | Domain service containers | Compose JDBC URLs are listed in the database table below. |

Compose initializes these PostgreSQL databases and development credentials:

| Service | Database (`POSTGRES_DB`) | User (`POSTGRES_USER`) | Password (`POSTGRES_PASSWORD`) | Host port | Compose JDBC URL |
|---|---|---|---|---:|---|
| Identity | `identity_db` | `identity_user` | `identity_pass` | 5432 | `jdbc:postgresql://identity_postgres:5432/identity_db` |
| Profile | `profile_db` | `profile_user` | `profile_pass` | 5433 | `jdbc:postgresql://profile-db:5432/profile_db` |
| Academic | `academy_db` | `academy_user` | `academy_pass` | 5435 | `jdbc:postgresql://academy_postgres:5432/academy_db` |
| Enrollment | `enroll_db` | `enroll_user` | `enroll_pass` | 5436 | `jdbc:postgresql://enroll_postgres:5432/enroll_db` |

These are development values defined in `docker-compose-db.yml`, not production credentials. The host mappings are bound to `127.0.0.1`; when connecting from Java processes on the host, use `localhost` and the mapped ports. Inside Docker, application JDBC URLs use the database container hostnames and port `5432`.

The Compose file configures Kafka with a single broker/controller, internal listener `kafka:29092`, host listener `localhost:9092`, replication factor 1, and three partitions. Compose supplies the following Kafka container settings; applications should use the bootstrap variables above:

```text
KAFKA_NODE_ID=1
KAFKA_PROCESS_ROLES=broker,controller
KAFKA_LISTENERS=PLAINTEXT://:29092,PLAINTEXT_HOST://:9092,CONTROLLER://:9093
KAFKA_ADVERTISED_LISTENERS=PLAINTEXT://kafka:29092,PLAINTEXT_HOST://localhost:9092
KAFKA_CONTROLLER_LISTENER_NAMES=CONTROLLER
KAFKA_LISTENER_SECURITY_PROTOCOL_MAP=CONTROLLER:PLAINTEXT,PLAINTEXT:PLAINTEXT,PLAINTEXT_HOST:PLAINTEXT
KAFKA_CONTROLLER_QUORUM_VOTERS=1@kafka:9093
KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR=1
KAFKA_TRANSACTION_STATE_LOG_REPLICATION_FACTOR=1
KAFKA_TRANSACTION_STATE_LOG_MIN_ISR=1
KAFKA_GROUP_INITIAL_REBALANCE_DELAY_MS=0
KAFKA_NUM_PARTITIONS=3
```

#### PowerShell example for local-only secrets

```powershell
$rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
$bytes = New-Object byte[] 32
$rng.GetBytes($bytes)
$env:JWT_SECRET_KEY = [Convert]::ToBase64String($bytes)
$rng.Dispose()
$env:APP_ADMIN_USERNAME = 'uniflow-admin'
$env:APP_ADMIN_PASSWORD = 'replace-with-a-unique-local-password'
$env:GITHUB_TOKEN = ''
```

For Bash, set the same variables in the launching shell; for example, `export JWT_SECRET_KEY="$(openssl rand -base64 32)"`. A single shared JWT secret is needed so the Gateway and all token-validating services can verify Identity's tokens.

### Database initialization

The supplied Compose database file creates the four databases automatically, with persistent named volumes. No manual SQL setup is needed when using it:

```powershell
docker compose -p uniflow -f docker/docker-compose-db.yml up -d identity-db profile-db academy-db enroll-db kafka
```

If using native PostgreSQL, create `identity_db`, `profile_db`, `academy_db`, and `enroll_db` with the users and development passwords in the table above, and ensure the service datasource settings point to those host ports. The service schema/runtime properties are primarily supplied by the external Config Server repository.

### Startup order and commands

#### Option A: Docker Compose images

The application Compose file uses published `dimitar0303/*` images; it does not build the modules from the current checkout. Set the environment values first, start databases/Kafka, then start the services:

```powershell
docker compose -p uniflow -f docker/docker-compose-db.yml up -d identity-db profile-db academy-db enroll-db kafka
docker compose -p uniflow -f docker/docker-compose.yml up -d
```

Compose dependencies start Config Server, then Eureka and the services/Gateway. The database stack is started separately because the application Compose file does not declare database `depends_on` entries. To build/test code from this checkout instead, use the Maven commands below.

#### Option B: Run services with Maven Wrapper

Start the database/Kafka containers first, then launch each command in its own terminal. Start in this order:

1. Config Server
2. Eureka Server
3. Identity, Profile, Academic, and Enrollment services
4. Gateway

On Windows PowerShell:

```powershell
.\mvnw.cmd -pl configserver spring-boot:run
.\mvnw.cmd -pl eurekaserver spring-boot:run
.\mvnw.cmd -pl identity-service spring-boot:run
.\mvnw.cmd -pl profile-service spring-boot:run
.\mvnw.cmd -pl academic-service spring-boot:run
.\mvnw.cmd -pl enroll-service spring-boot:run
.\mvnw.cmd -pl gatewayserver spring-boot:run
```

The commands above are examples to run in separate terminals, not a single sequential shell script. The Config Server uses the external Git repository; the host-run services default to Config Server at `http://localhost:8071`.

On Unix/macOS, use the same commands in separate terminals with `./mvnw`:

```shell
./mvnw -pl configserver spring-boot:run
./mvnw -pl eurekaserver spring-boot:run
./mvnw -pl identity-service spring-boot:run
./mvnw -pl profile-service spring-boot:run
./mvnw -pl academic-service spring-boot:run
./mvnw -pl enroll-service spring-boot:run
./mvnw -pl gatewayserver spring-boot:run
```

### Health and discovery verification

| Component | URL |
|---|---|
| Config Server readiness | `http://localhost:8071/actuator/health/readiness` |
| Config Server Identity config | `http://localhost:8071/identity/default` |
| Eureka dashboard | `http://localhost:8761` |
| Eureka readiness | `http://localhost:8761/actuator/health/readiness` |
| Identity readiness | `http://localhost:8080/actuator/health/readiness` |
| Profile readiness | `http://localhost:8081/actuator/health/readiness` |
| Academic readiness | `http://localhost:8090/actuator/health/readiness` |
| Enrollment readiness | `http://localhost:9000/actuator/health/readiness` |
| Gateway Actuator health | `http://localhost:8072/actuator/health` |

The Compose health checks for the protected domain-service actuator URLs accept HTTP `200`, `401`, or `403`; a protected health endpoint may therefore return an authorization response while Compose considers the container healthy. The Gateway Compose service has no explicit healthcheck in the checked-in file.

### Running tests and building

Run all module tests from the root:

```powershell
.\mvnw.cmd test
```

Run a single module's tests:

```powershell
.\mvnw.cmd -pl academic-service test
```

Build and verify the full reactor:

```powershell
.\mvnw.cmd clean verify
```

Use `./mvnw` instead of `.\mvnw.cmd` on Unix/macOS. The repository currently has a Spring Boot context test per module; the commands above run those existing tests.

## Operational Notes

- Keep JWT secrets, Config Server credentials, admin credentials, and database passwords out of source control. Rotate the shared JWT signing key deliberately because changing it invalidates issued tokens.
- Restrict Config Server and Actuator endpoints in production. The Config Server YAML exposes all Actuator endpoints, and the linked `application.yml` exposes refresh and other management endpoints.
- The stack's Kafka and PostgreSQL Compose images are not fully patch-pinned (`apache/kafka:latest` and `postgres:15`). Pin immutable image versions/digests for reproducible production deployments.
- The Profile endpoints `GET /api/profiles/search/student` and `GET /api/profiles/search/professor` accept a request body despite using GET; confirm client/proxy support or change the API design before depending on those routes broadly.
- `identity-service/README.md` predates the current API and documents routes such as `/api/users/register` that do not match the controller; this task leaves it unchanged and uses source-verified routes in the root guide.