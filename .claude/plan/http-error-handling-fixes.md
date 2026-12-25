# Implementation plan: HTTP error handling fixes

Spec: `.claude/spec/http-error-handling-fixes.md`

## Context

The catch-all in `GlobalExceptionHandler` turns Spring's client errors into 500 (should be 415 / 405). Separately, an unacceptable `Accept` header is detected only after the service has committed, so the client gets 406 although the account was created (and, by inference, money moved). A retry would then duplicate the operation.

## Current state

- Neither controller declares `produces`.
- `GlobalExceptionHandler` has a private `build(HttpStatus, String)` helper returning the `ApiResponse` envelope.
- Failing tests for these cases already exist:
  - `AccountCreateApiTest`: 415 (wrong and missing `Content-Type`), 405, 406 on create.
  - `EndpointContractApiTest`: 406 on deposit, withdraw and transfer, checking balances and transaction rows.
  - Both classes have `AopEnabled` subclasses, so the cases also run with the demo aspects on.

## Steps

### 1. Baseline
Run `./mvnw verify` and record which tests fail. Expected: only the cases above, including the three money-moving 406 tests (this confirms the spec's inference). Report anything else before changing code.

### 2. Controllers: reject before the method runs
- `controller/AccountController.java`: `@RequestMapping(value = "/api/accounts", produces = MediaType.APPLICATION_JSON_VALUE)`
- `controller/TransactionController.java`: the same with `"/api/transactions"`
- Add the `org.springframework.http.MediaType` import to both.

Services and transaction logic stay untouched.

### 3. `exception/GlobalExceptionHandler.java`: three handlers above the catch-all

| Exception | Status | Message | Headers |
|---|---|---|---|
| `HttpMediaTypeNotSupportedException` | 415 | `Unsupported content type` | `Content-Type: application/json` |
| `HttpRequestMethodNotSupportedException` | 405 | `Method not allowed` | `ex.getHeaders()` (keeps `Allow`) + `Content-Type: application/json` |
| `HttpMediaTypeNotAcceptableException` | 406 | `Only application/json responses are supported` | `Content-Type: application/json` |

Use one small overload of `build` that takes extra `HttpHeaders` and always sets the JSON content type; leave the existing `build` and handlers as they are.

The spec requires the explicit content type only for 406. It is set on 405 too because `PUT /api/accounts` with `Accept: application/xml` would otherwise be unable to write the envelope.

### 4. Tests: cover what the spec requires but nothing asserts
- `AccountCreateApiTest`: assert the three messages, the `Allow` header on 405, and the JSON envelope and content type on 406.
- Add one case: `PUT /api/accounts` with `Accept: application/xml` gives 405.

### 5. `README.md`
Extend the "Error codes" line with 405 method not allowed, 406 unacceptable `Accept` header, 415 unsupported content type.

## Verification

1. `./mvnw verify` passes, including the existing `BankingApiIntegrationTest`.
2. The 406 tests show no new account, unchanged balances and no new transaction rows.
3. Optional check against the running app: send `Accept: application/xml` to deposit, then GET the balance and confirm it is unchanged.

## Out of scope

- Services, repositories, entities, DTOs, existing status codes and messages, and the catch-all.
- The padded-email question, which is still open in the spec.
- Related gap, from reading the code and not reproduced: an unknown URL probably also returns 500, because the catch-all would take Spring's `NoResourceFoundException`. It is not in the spec, so it needs your decision before being added.
