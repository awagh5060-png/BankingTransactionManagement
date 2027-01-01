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

## Web app and login
The React app (Vite) lives in `frontend/`. Start the backend first, then:
```
cd frontend
npm install
npm run dev
```
Open http://localhost:5173, choose **Create a login**, then open an account.

- **Connection:** the browser only talks to Vite, which forwards `/api` to `http://localhost:8080` (`vite.config.js`;
  override with the env var `API_URL`). One origin, so no CORS setup. When you host the built app (`npm run build`),
  the web server must forward `/api` the same way, and the site must use HTTPS.
- **Login:** `POST /api/auth/login` returns a JWT, valid for 1 hour (`JWT_LIFETIME`, e.g. `30m`). Send it with every
  other request as `Authorization: Bearer <token>`. The server keeps no session. Passwords are stored as BCrypt hashes.
- **Signing key:** set the env var `JWT_SECRET` (at least 32 random characters, never committed). Without it a random
  key is made at each start, so everyone has to log in again after a restart.
- **Logout:** the web app forgets the token. The server cannot cancel a token, so a copied one works until it expires;
  a role change also only counts from the next login.
- **Ownership:** you see and use only accounts you opened (`accounts.owner_username`), but can transfer to any account.
  The rules are in `security.AccountAccess`, applied with `@PreAuthorize` on the controllers.
- **Admin:** set `ADMIN_PASSWORD` (and optionally `ADMIN_USERNAME`, default `admin`) before starting the backend to
  create a login that can use every account. Accounts created before logins existed have no owner, so only an admin sees them.

## API
All responses use `{ "success", "message", "data", "timestamp" }`.

| Method | URL | Success | Notes |
|---|---|---|---|
| POST | `/api/auth/register` | 201 | `{fullName, username, password}`; 409 if the username is taken |
| POST | `/api/auth/login` | 200 | `{username, password}`, returns `{token, user}`; 401 if wrong |
| GET | `/api/auth/me` | 200 | the logged-in user; 401 if not logged in |
| POST | `/api/accounts` | 201 | `{accountHolderName, email}` |
| GET | `/api/accounts` | 200 | your accounts; all accounts for an admin |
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

Everything except register and login needs a login.

Error codes: 400 validation or invalid request, 401 not logged in, 403 not your account, 404 not found, 409 closed account or concurrent update, 422 insufficient balance.

Postman collection: `postman/BankingAOP.postman_collection.json` (run the folders top to bottom).
Run **Login** first: it registers a Postman user, logs in, and saves the token that all other requests send.

### Example
```
POST /api/transactions/withdraw   {"accountNumber":"ACC9946503455","amount":999}
422  {"success":false,"message":"Insufficient balance in account ACC9946503455","data":null,...}
```

## Tests
`BankingApiIntegrationTest` (18 tests): account create/update/validation, deposit, withdraw, insufficient balance,
transfer success/failure/same account/unknown/closed account, closing, history filters, and a 10-thread concurrent
withdrawal test. Plus a context-load test.

## Phase 3: AOP fundamentals

**Concepts**
| Term | Meaning | In this project |
|---|---|---|
| Cross-cutting concern | Logic needed in many places (logging, security, timing) | logging deposits |
| Aspect | Class holding such a concern | `aspect.demo.FundamentalsAspect` |
| Advice | Code to run, plus when (`@Before`, `@After`, `@Around`...) | `logBeforeDeposit()` |
| Pointcut | Expression selecting which methods get the advice | `execution(public * ...TransactionService.deposit(..))` |
| Join point | One concrete method call that matched | a single `deposit(...)` call |
| Target | The real object being advised | the original `TransactionService` |
| Proxy | Object Spring injects instead of the target; it runs advice, then calls the target | `TransactionService$$SpringCGLIB$$0` |
| Weaving | Linking aspects to targets; Spring AOP does it at runtime by creating proxies | at startup |

JDK vs CGLIB: a JDK proxy implements the target's interfaces; CGLIB subclasses the target class. Spring Boot defaults to CGLIB,
so `TransactionService` (no interface) is proxied as a subclass. Consequence: final classes/methods cannot be advised.

**Demo aspects are off by default.** Enable with `aop.demo.enabled=true` (property or env var `AOP_DEMO_ENABLED=true`).
Then a deposit logs:
```
[AOP @Before] deposit on proxy-wrapped TransactionService with args [DepositRequest[accountNumber=ACC5692781318, amount=50.00, description=p3]]
```
Test: `aop/FundamentalsAspectTest` (proxy type checks, advice runs for deposit, not for other methods).

## Phase 4: Advice types

All five advice types live in `aspect.demo.AdviceTypesAspect` (also gated by `aop.demo.enabled=true`).

| Advice | Runs | Attached to | Can see |
|---|---|---|---|
| `@Before` | before the method | deposit, transfer | arguments |
| `@After` | always, like `finally` | deposit, withdraw, transfer | arguments (not result or exception) |
| `@AfterReturning(returning=)` | only on normal return | transfer | return value (transaction id, reference, status) |
| `@AfterThrowing(throwing=)` | only when an exception is thrown | withdraw, transfer | the exception (typed: only `InsufficientBalanceException`) |
| `@Around` | wraps the call | transfer | arguments, result, exception; must call `proceed()` |

**Execution order** for one call (same aspect), outermost first:
`@Around` start -> `@Before` -> target method -> `@AfterReturning` / `@AfterThrowing` -> `@After` -> `@Around` end.
Advice only observes an exception; it still reaches the caller (and `@Transactional` still rolls back), so `@Around` must rethrow.

Real output of a successful transfer:
```
[Phase4 @Around] transfer start args=[TransferRequest[...amount=1.00...]]
[Phase4 @Before] transfer args=[TransferRequest[...]]
[Phase4 @AfterReturning] transfer -> transactionId=8 reference=TXN-A626E254431942B1 status=COMPLETED
[Phase4 @After] transfer processing complete
[Phase4 @Around] transfer returned TransactionResponse[...] in 4 ms
```
A transfer with insufficient balance replaces `@AfterReturning` with `@AfterThrowing` and ends with
`[Phase4 @Around] transfer threw InsufficientBalanceException after 4 ms`.

Tests: `aop/AdviceTypesAspectTest` (11 tests: one or more per advice, plus success and failure ordering).
