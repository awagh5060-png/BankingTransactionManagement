# Banking & Transaction Management System (Spring AOP learning project)

A banking REST API built to learn **Spring AOP** step by step. The banking code comes first;
AOP aspects are added on top in later phases without changing the business code.

**Progress:** Phase 1 (setup) done, Phase 2 (basic banking) done. Next: Phase 3 (AOP fundamentals).

## Technology
Java 21, Spring Boot 4.2.1, Maven, PostgreSQL, Spring Data JPA (Hibernate 7), Spring AOP (`spring-boot-starter-aspectj`),
Bean Validation, Lombok, JUnit 5 + Mockito, H2 (tests only).

## Architecture
`Controller -> Service -> Repository -> PostgreSQL`, with DTOs (records) at the edges and a
`GlobalExceptionHandler` that turns exceptions into the same `ApiResponse` envelope.

Packages under `com.example.banking`: `controller`, `service`, `repository`, `entity`, `dto.request`,
`dto.response`, `mapper`, `enums`, `exception`, `util` (later: `aspect`, `annotation`, `config`).

### Database
- `accounts`: unique `account_number`, `balance NUMERIC(19,2)` with `CHECK (balance >= 0)`, status `ACTIVE|CLOSED`, `version` column.
- `transactions`: unique `transaction_reference`, nullable `source_account_id` / `destination_account_id`
  (deposit has no source, withdrawal has no destination), `CHECK (amount > 0)`, indexes on both foreign keys and `created_at`.
- One account has many transactions, as source or destination.

### Safety rules
- Money is always `BigDecimal` (2 decimals).
- Deposit, withdraw and transfer run in `@Transactional` methods; a transfer commits both balance changes or none.
- Concurrency: accounts are loaded with a pessimistic lock (`SELECT ... FOR UPDATE`). A transfer locks the two
  accounts in alphabetical account-number order so opposite transfers cannot deadlock. `@Version` is a second safety net.
- Closing an account keeps the row (history stays valid), only sets status `CLOSED`, and is allowed only at zero balance.

## Setup
1. Install PostgreSQL and create the database: `CREATE DATABASE bankdb;`
2. Copy `src/main/resources/application-dev.properties.example` to `application-dev.properties` and put your
   password in it. That file is git-ignored. In other environments use the env vars `DB_URL`, `DB_USERNAME`,
   `DB_PASSWORD` and `SPRING_PROFILES_ACTIVE`.
3. Run: `./mvnw spring-boot:run` (server on http://localhost:8080). Tables are created automatically (`ddl-auto=update`).
4. Test: `./mvnw verify` (uses in-memory H2, no PostgreSQL needed).

## API
All responses use `{ "success", "message", "data", "timestamp" }`.

| Method | URL | Success | Notes |
|---|---|---|---|
| POST | `/api/accounts` | 201 | `{accountHolderName, email}` |
| GET | `/api/accounts` | 200 | |
| GET | `/api/accounts/{id}` | 200 | 404 if missing |
| GET | `/api/accounts/{id}/balance` | 200 | |
| PUT | `/api/accounts/{id}` | 200 | not allowed on closed accounts |
| DELETE | `/api/accounts/{id}` | 200 | closes the account; 400 if balance is not zero |
| POST | `/api/transactions/deposit` | 201 | `{accountNumber, amount, description?}` |
| POST | `/api/transactions/withdraw` | 201 | 422 if balance too low |
| POST | `/api/transactions/transfer` | 201 | `{sourceAccountNumber, destinationAccountNumber, amount}` |
| GET | `/api/transactions/{id}` | 200 | includes `transactionStatus` |
| GET | `/api/transactions/account/{accountId}` | 200 | newest first |
| GET | `/api/transactions/account/{accountId}/history` | 200 | optional `type`, `from`, `to` (`yyyy-MM-dd`) |

Error codes: 400 validation or invalid request, 404 not found, 409 closed account or concurrent update, 422 insufficient balance.

Postman collection: `postman/BankingAOP.postman_collection.json` (run the folders top to bottom).

### Example
```
POST /api/transactions/withdraw   {"accountNumber":"ACC9946503455","amount":999}
422  {"success":false,"message":"Insufficient balance in account ACC9946503455","data":null,...}
```

## Tests
`BankingApiIntegrationTest` (18 tests): account create/update/validation, deposit, withdraw, insufficient balance,
transfer success/failure/same account/unknown/closed account, closing, history filters, and a 10-thread concurrent
withdrawal test. Plus a context-load test.
