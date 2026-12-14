# BancaRojo — Banking REST API

[![CI](https://github.com/RojoPedro/bancarojo/actions/workflows/ci.yml/badge.svg)](https://github.com/RojoPedro/bancarojo/actions/workflows/ci.yml)

Containerized digital banking REST API built with **Java 21** and **Spring Boot 3.5**, featuring JWT authentication, atomic `@Transactional` money transfers, automated fraud detection, OpenAPI/Swagger documentation, **PostgreSQL 16**, and **Redis 7**.

---

## Architecture

```mermaid
flowchart LR
    Client["API Client / Swagger UI"] --> Security["Spring Security<br/>JwtAuthFilter + JwtService"]
    Security --> Controllers["REST Controllers<br/>Auth · User · Account · Transaction"]
    Controllers --> Services["Domain Services<br/>AccountService · TransactionService"]
    Services --> Fraud["FraudDetectionService<br/>High-Amount &amp; Velocity Rules"]
    Services --> Repos["Spring Data JPA Repositories"]
    Fraud --> Repos
    Repos --> PG[("PostgreSQL 16")]
    Services --> Redis[("Redis 7")]
    Controllers -.-> Errors["GlobalExceptionHandler<br/>Structured ErrorResponse"]
```

---

## Modules & Endpoints

Located in `backend/src/main/java/bancarojo_backend/controller`:

- **`AuthController`** — User registration, login & JWT token issuance
- **`UserController`** — User profile management
- **`AccountController`** — Bank account creation, status & balance queries
- **`TransactionController`** — Atomic `@Transactional` transfers & deposits with daily-limit validation, `BigDecimal` precision, and automated `FraudDetectionService` checks (`UNUSUAL_AMOUNT` > €5,000, `RAPID_SUCCESSION` > 5 tx/hour)

---

## Tech Stack

- **Java 21** + **Spring Boot 3.5.13**
- **Spring Web**, **Spring Data JPA**, **Spring Security** (stateless JWT), **Bean Validation**, **SpringDoc OpenAPI**
- **PostgreSQL 16** + **Redis 7** (`backend/compose.yaml`)
- **Docker** (`backend/Dockerfile`) + **GitHub Actions CI** (JUnit 5 + Mockito)

---

## Local Setup

```bash
cd backend
cp .env.example .env
docker compose up -d
./mvnw spring-boot:run
```

## Running Tests

```bash
cd backend
./mvnw test
```

## License

Released under the **MIT License** — see [`LICENSE`](./LICENSE) for details.
