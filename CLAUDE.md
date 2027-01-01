# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

Banking REST API (`com.example.banking`) built as a **Spring AOP learning project**: the banking code comes first (Phases 1–2 done), and AOP aspects are meant to be added on top in later phases (Phase 3+) without changing business code. Planned but not yet existing package: `annotation`. A React web app lives in `frontend/`. Stack: Java 21, Spring Boot 4.2.1, Maven, PostgreSQL, Spring Data JPA, `spring-boot-starter-aspectj`, Lombok. Spring Boot 4 uses the new starter names (e.g. `spring-boot-starter-webmvc`, `*-test` starters).

## Commands

Use the Maven wrapper (on Windows PowerShell: `.\mvnw`).

- Run app: `./mvnw spring-boot:run` (http://localhost:8080)
- Build + all tests: `./mvnw verify`
- Single test class: `./mvnw test -Dtest=BankingApiIntegrationTest`
- Single test method: `./mvnw test -Dtest=BankingApiIntegrationTest#methodName`

- Web app (`cd frontend` first): `npm run dev` (http://localhost:5173, proxies `/api` to 8080), `npm run build`

No linter is configured.

## Local setup

- Needs PostgreSQL with database `bankdb`. Copy `src/main/resources/application-dev.properties.example` to `application-dev.properties` (git-ignored) and set the password. `application.properties` defaults to the `dev` profile; outside local dev use env vars `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `SPRING_PROFILES_ACTIVE`.
- Schema is auto-managed with `ddl-auto=update` (no migrations).
- Tests do **not** need PostgreSQL: `src/test/resources/application.properties` points at in-memory H2 in PostgreSQL mode with `create-drop`.

## Architecture

Layering: `controller -> service -> repository -> DB`, with record DTOs in `dto.request` / `dto.response`, hand-written `mapper` classes between entities and responses, and `util.AccountNumberGenerator`.

- Every response, success or error, uses the `ApiResponse` envelope (`success`, `message`, `data`, `timestamp`). `exception.GlobalExceptionHandler` maps custom exceptions to it: 400 validation/invalid request, 404 not found, 409 closed account or concurrent update, 422 insufficient balance. Add new failure modes as exceptions mapped there.
- `TransactionService` is the core. Deposit, withdraw and transfer are `@Transactional`; a transfer commits both balance changes and the transaction row, or nothing.
- Concurrency design (keep it intact when changing money flows): accounts are loaded via `AccountRepository.findByAccountNumberForUpdate` (pessimistic `SELECT ... FOR UPDATE`). Transfers lock the two accounts in alphabetical account-number order to avoid deadlocks. `@Version` on `Account` is a secondary safety net.
- Login: stateless JWT, HS256 (`config.SecurityConfig`, `config.JwtConfig`, `security.TokenService`). `AuthController.login` returns the token; clients send it as `Authorization: Bearer`. No sessions, no CSRF, no logout endpoint. Key from `JWT_SECRET` (random per start if unset). Security errors go through `GlobalExceptionHandler` (401/403).
- Ownership: `Account.ownerUsername` is filled by JPA auditing (`@CreatedBy`). `security.AccountAccess` holds the rules, applied with `@PreAuthorize` on controllers; services stay free of security code. New account endpoints need such a guard. Unknown ids pass the guard so the service returns 404.
- Money is `BigDecimal` with scale 2; `normalize()` uses `RoundingMode.UNNECESSARY`, so amounts with more than 2 decimals are rejected rather than rounded.
- Closing an account (`DELETE /api/accounts/{id}`) is a soft close: status `CLOSED`, allowed only at zero balance; the row stays so transaction history remains valid.
- A `Transaction` has nullable `sourceAccount` (deposit) and nullable `destinationAccount` (withdrawal). History filtering uses JPA Specifications in `repository.TransactionSpecs`; the `to` date is inclusive (service adds one day).
- DB-level `CHECK` constraints exist (`balance >= 0`, `amount > 0`) in addition to service validation.

## Tests

`BankingApiIntegrationTest` (full-context, MockMvc against H2, includes a 10-thread concurrent withdrawal test) plus `BankingApplicationTests` (context load). MockMvc banking tests import `AdminRequests`, which sends every request as an admin; `AuthApiTest` covers login, tokens and ownership. There are no unit tests for individual services. A Postman collection lives in `postman/`; the API table is in `README.md`.
