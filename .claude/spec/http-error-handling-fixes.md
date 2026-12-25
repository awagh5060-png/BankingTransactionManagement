# Spec: HTTP error handling fixes

**Status:** proposed, not implemented.

## Problem

Tests for `POST /api/accounts` found these:

| Request | Now | Expected |
|---|---|---|
| `Content-Type: text/plain`, or no `Content-Type` | 500 | 415 |
| `PUT /api/accounts` (no such mapping) | 500 | 405 |
| `Accept: application/xml` with a valid body | 406, **but the account is created** | 406, nothing saved |

Causes:

- The `@ExceptionHandler(Exception.class)` catch-all in `GlobalExceptionHandler` also catches Spring's own client errors, so they become 500.
- The response format is checked only when the response is written, after the service has committed. A client that retries creates a duplicate account.

Deposit, withdraw and transfer do the same: tests show each one moves the money, records the transaction and then answers 406. A client that retries moves the money twice. This is the most serious of the problems.

## Changes

### 1. `controller/AccountController.java` and `controller/TransactionController.java`

Declare the response type on the class-level mapping, so an unacceptable `Accept` header is rejected before the controller method runs:

```java
@RequestMapping(value = "/api/accounts", produces = MediaType.APPLICATION_JSON_VALUE)
```

Do the same for `TransactionController`, keeping its existing path.

### 2. `exception/GlobalExceptionHandler.java`

Add explicit handlers ahead of the catch-all, all using the `ApiResponse` envelope:

| Exception | Status | Message |
|---|---|---|
| `HttpMediaTypeNotSupportedException` | 415 | `Unsupported content type` |
| `HttpRequestMethodNotSupportedException` | 405 | `Method not allowed` (keep the `Allow` header) |
| `HttpMediaTypeNotAcceptableException` | 406 | `Only application/json responses are supported` |

The 406 handler is needed because change 1 raises this exception, which the catch-all would otherwise take. It must set `Content-Type: application/json` on the response itself.

### 3. `README.md`

Add 405, 406 and 415 to the documented error statuses.

## Not changing

- Services, repositories, entities and DTOs.
- Existing status codes (400, 404, 409, 422) and their messages.
- The catch-all, which stays for real server errors.

## Done when

- `./mvnw verify` passes, including the tests that fail today for the cases above.
- A request with `Accept: application/xml` to create, deposit, withdraw or transfer changes nothing in the database.

## Open question

An email with leading or trailing spaces is rejected with 400, while a padded name is accepted and trimmed. The `email().trim()` call in `AccountService.createAccount` therefore never removes anything. Should padded emails be accepted? No change is proposed until that is decided.
