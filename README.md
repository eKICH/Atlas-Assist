# Atlas Assist: Payment Investigation & Support Microservice

A Java / Spring Boot microservice that investigates mock customer payments and creates support cases for the ones that need human follow-up. It focuses on correctness, tenant isolation, idempotency and testing.

- **Stack:** Java 21 (17+ works), Spring Boot 3.5, Spring Web, Spring Data JPA, Jakarta Validation, PostgreSQL 16, Flyway, springdoc-openapi, Testcontainers, Docker Compose.
- **Voice bonus:** not implemented (see [Bonus: voice assistant](#bonus-voice-assistant)).

## Contents

1. [Architecture](#architecture)
2. [Run it](#run-it)
3. [Demo tokens and demo data](#demo-tokens-and-demo-data)
4. [API reference](#api-reference)
5. [Sample requests](#sample-requests)
6. [Investigation rules](#investigation-rules)
7. [How idempotency works](#how-idempotency-works)
8. [Tests](#tests)
9. [Architecture decisions](#architecture-decisions)
10. [Tradeoffs and known limitations](#tradeoffs-and-known-limitations)
11. [Bonus: voice assistant](#bonus-voice-assistant)
12. [Use of AI tools](#use-of-ai-tools)

## Architecture

```mermaid
flowchart LR
    Client["Agent client (Swagger, curl)"] -->|"Bearer token"| Atlas["atlas-assist :8080"]
    Atlas --> DB[("PostgreSQL")]
    Atlas -->|"GET /payments"| Mock["mock-provider :8090"]
    Atlas -->|"POST /notifications"| Mock
```

Two deployable services plus a database, all started by one `docker compose up`:

| Service | Role |
|---|---|
| `atlas-assist` | The microservice under review. It owns the database, authenticates agents, enforces tenant isolation, applies the investigation rules and manages support cases. |
| `mock-provider` | A tiny, separate Spring Boot app that plays the outside world: a deterministic payment lookup and a notification webhook. It knows nothing about tenants, like a real third party. |
| PostgreSQL | Used only by `atlas-assist`. |

### Request path inside `atlas-assist`

```
HTTP -> TokenAuthFilter (token -> tenant) -> Controller (DTO + validation)
     -> Service (rules, idempotency) -> Repository (always tenant-scoped) -> PostgreSQL
                                     -> PaymentProvider / Notifier (HTTP, with timeouts)
```

### Package layout (`atlas-assist/src/main/java/com/example/atlas/atlas_assist`)

```
account/        entity, repository, service, controller, DTOs
investigation/  entity, repository, service, controller, outcome rules, DTOs
supportcase/    entity, repository, service (idempotency), controller, DTOs
integration/    PaymentProvider and Notifier interfaces, HTTP adapters, client config
security/       bearer-token filter, tenant context, token configuration
common/         error handling, OpenAPI config, masking helper, shared exceptions
```

## Run it

Prerequisites: Docker (with Compose). To run the tests or develop without containers you also need Java 17+.

### Everything in containers

```bash
docker compose up --build -d
docker compose ps                      # db healthy, both apps running
```

- Swagger UI: <http://localhost:8080/swagger-ui.html> (click **Authorize** and paste a demo token)
- Health: <http://localhost:8080/actuator/health>
- PostgreSQL is exposed on host port `5442`.

Stop and wipe data: `docker compose down -v`.

### Smoke test the running stack

```bash
chmod +x scripts/smoke-test.sh
./scripts/smoke-test.sh
```

It exercises accounts, all six investigation outcomes, tenant isolation, idempotent retries, a changed-payload conflict and a notification failure. Every line should print `PASS`.

### Develop from the IDE (optional)

```bash
docker compose up -d db                              # database only
cd mock-provider && ./mvnw spring-boot:run           # port 8090
cd atlas-assist  && ./mvnw spring-boot:run           # port 8080
```

If your database is on a different host port, set `DB_URL`, for example `DB_URL=jdbc:postgresql://localhost:5442/atlas`.

### Configuration (environment variables)

| Variable | Purpose | Default |
|---|---|---|
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | Database connection | local PostgreSQL, user and password `atlas` |
| `PROVIDER_BASE_URL` | Where the mock provider lives | `http://localhost:8090` |
| `PROVIDER_CONNECT_TIMEOUT_MS`, `PROVIDER_READ_TIMEOUT_MS` | Provider call timeouts | `1000`, `2000` |
| `TENANT_A_TOKEN`, `TENANT_B_TOKEN` | The two bearer tokens | demo values below |

## Demo tokens and demo data

These are fake, demo-only values. Override them with the environment variables above for anything else.

| Tenant | Bearer token |
|---|---|
| `tenant-a` | `demo-token-tenant-a` |
| `tenant-b` | `demo-token-tenant-b` |

Seeded accounts (migration `V3__seed_demo_accounts.sql`):

| Tenant | Account number | Holder | Status |
|---|---|---|---|
| tenant-a | `ACC-1001` | Alice Wanjiru | ACTIVE |
| tenant-a | `ACC-1002` | Peter Kamau | ACTIVE |
| tenant-a | `ACC-1003` | Grace Achieng | CLOSED |
| tenant-b | `ACC-1001` | Brian Otieno | ACTIVE |
| tenant-b | `ACC-2001` | Faith Njeri | ACTIVE |
| tenant-b | `ACC-2002` | Daniel Mwangi | ACTIVE |

`ACC-1001` exists in both tenants with different holders on purpose, to show that isolation is real.

### Demo payment references

The mock provider decides the result from the reference prefix, so behavior is fully deterministic. Any suffix works (for example `PAY-OK-1001`).

| Reference prefix | Provider behavior | Investigation outcome |
|---|---|---|
| `PAY-OK-` | Applied, token issued | `APPLIED_WITH_TOKEN` |
| `PAY-NOTOKEN-` | Applied, no token | `APPLIED_NO_TOKEN` |
| `PAY-PENDING-` | Pending | `PENDING` |
| `PAY-REVERSED-` | Reversed | `REVERSED` |
| `PAY-DOWN-` | HTTP 503 | `PROVIDER_UNAVAILABLE` |
| `PAY-SLOW-` | Responds after 5 s (client timeout is 2 s) | `PROVIDER_UNAVAILABLE` |
| `PAY-NOTIFYFAIL-` | Not found, **and** its case notification returns 503 | `NOT_FOUND`, then notification `FAILED` |
| anything else | HTTP 404 | `NOT_FOUND` |

## API reference

All `/api/**` endpoints need `Authorization: Bearer <token>`. The tenant is derived from the token only.

| Method and path | Purpose | Success |
|---|---|---|
| `GET /api/accounts/{accountNumber}` | Find an account in the caller's tenant | `200` |
| `POST /api/payment-investigations` | Investigate an account's payment reference | `200` (every outcome, including `PROVIDER_UNAVAILABLE`) |
| `POST /api/support-cases` | Create a case from an eligible investigation. Requires an `Idempotency-Key` header | `201` created, `200` replay of an earlier identical request |
| `GET /api/support-cases/{id}` | Retrieve a case | `200` |
| `GET /api/support-cases?page=0&size=20` | List cases, newest first (size 1 to 100) | `200` |

Error responses share one shape: `{ "timestamp", "status", "error", "message", "path" }`.

| Status | Meaning |
|---|---|
| `400` | Validation failed, malformed JSON or id, or missing `Idempotency-Key` |
| `401` | Missing or invalid bearer token |
| `404` | Not found **in the caller's tenant** (also used for other tenants' resources) |
| `409` | `Idempotency-Key` reused with a different payload, or the investigation already has a case |
| `422` | The investigation is not eligible for a case |
| `500` | Unexpected error (details are logged, never returned) |

## Sample requests

```bash
A="Authorization: Bearer demo-token-tenant-a"
B="Authorization: Bearer demo-token-tenant-b"

# 1. Find an account
curl -H "$A" http://localhost:8080/api/accounts/ACC-1001

# 2. Same number, other tenant: different holder
curl -H "$B" http://localhost:8080/api/accounts/ACC-1001

# 3. Another tenant's account: 404
curl -i -H "$A" http://localhost:8080/api/accounts/ACC-2001

# 4. Investigate a payment (applied, token available)
curl -X POST http://localhost:8080/api/payment-investigations \
  -H "$A" -H "Content-Type: application/json" \
  -d '{"accountNumber":"ACC-1001","paymentReference":"PAY-OK-1001"}'
```

Example response of request 4:

```json
{
  "investigationId": "0b7c0e1e-0000-0000-0000-000000000000",
  "accountNumber": "ACC-1001",
  "paymentReference": "PAY-OK-1001",
  "outcome": "APPLIED_WITH_TOKEN",
  "caseEligible": false,
  "token": "TKN-PAY-OK-1001",
  "advice": "Payment applied. Share the existing token with the customer."
}
```

```bash
# 5. Investigate a payment that does not exist, then open a case from it
curl -X POST http://localhost:8080/api/payment-investigations \
  -H "$A" -H "Content-Type: application/json" \
  -d '{"accountNumber":"ACC-1001","paymentReference":"PAY-MISSING-1001"}'
# -> copy "investigationId" from the response

curl -i -X POST http://localhost:8080/api/support-cases \
  -H "$A" -H "Content-Type: application/json" -H "Idempotency-Key: demo-key-0001" \
  -d '{"investigationId":"<investigationId>","note":"Customer called"}'      # 201

# 6. Retry with the same key and body: 200 and the same caseId
curl -i -X POST http://localhost:8080/api/support-cases \
  -H "$A" -H "Content-Type: application/json" -H "Idempotency-Key: demo-key-0001" \
  -d '{"investigationId":"<investigationId>","note":"Customer called"}'

# 7. Same key, different body: 409
curl -i -X POST http://localhost:8080/api/support-cases \
  -H "$A" -H "Content-Type: application/json" -H "Idempotency-Key: demo-key-0001" \
  -d '{"investigationId":"<investigationId>","note":"Something else"}'

# 8. Read and list
curl -H "$A" http://localhost:8080/api/support-cases/<caseId>
curl -H "$A" "http://localhost:8080/api/support-cases?page=0&size=5"
curl -i -H "$B" http://localhost:8080/api/support-cases/<caseId>              # 404, other tenant

# 9. Provider failure is never reported as "missing":
docker compose stop mock-provider
curl -X POST http://localhost:8080/api/payment-investigations \
  -H "$A" -H "Content-Type: application/json" \
  -d '{"accountNumber":"ACC-1001","paymentReference":"PAY-OK-1001"}'          # PROVIDER_UNAVAILABLE
docker compose start mock-provider
```

## Investigation rules

| Payment result | Outcome | Action | Case allowed |
|---|---|---|---|
| Applied, token available | `APPLIED_WITH_TOKEN` | Return the existing token | No |
| Applied, token missing | `APPLIED_NO_TOKEN` | Allow review case | Yes (`REVIEW`) |
| Pending | `PENDING` | Advise waiting | No |
| Reversed | `REVERSED` | Allow review case, no token | Yes (`REVIEW`) |
| Not found | `NOT_FOUND` | Allow missing-payment case | Yes (`MISSING_PAYMENT`) |
| Provider unavailable | `PROVIDER_UNAVAILABLE` | Advise retrying | No |

Only an explicit 404 from the provider means "not found". Timeouts, connection failures, 5xx responses, unexpected statuses and unreadable bodies all become `PROVIDER_UNAVAILABLE`. No code path maps an error to `NOT_FOUND`.

## How idempotency works

`POST /api/support-cases` needs an `Idempotency-Key` header (8 to 64 characters: letters, digits, `.`, `_`, `-`).

1. The service stores a SHA-256 hash of the normalized request payload with the case.
2. The database enforces `UNIQUE (tenant_id, idempotency_key)`, so keys are scoped per tenant.
3. **New key:** the case is created (`201`).
4. **Same key, same payload:** the existing case is returned (`200`), with no second insert and no second notification.
5. **Same key, different payload:** `409`.
6. **Concurrent identical requests:** exactly one insert wins the unique constraint. The others catch the violation, re-read the winner's row, compare hashes and return it. There is no check-then-insert window in Java, because the constraint is the real guard.
7. `UNIQUE (tenant_id, investigation_id)` means an investigation can only ever have one case, so a new key cannot create a duplicate. That attempt returns `409`.

## Tests

```bash
cd atlas-assist
./mvnw verify          # Docker must be running: integration tests start a throwaway PostgreSQL container
```

| Area | What is proven |
|---|---|
| Payment outcomes | Each of the six rules, in unit and API tests. Blank tokens count as missing. A reversed payment never leaks a token. |
| Provider failures | 5xx, connection refused, a real slow server hitting the client timeout, and unknown statuses all give `PROVIDER_UNAVAILABLE`, never `NOT_FOUND`. |
| Tenant isolation | Accounts, investigations and cases cannot be read or used across tenants (`404`). The provider is never called for a foreign account. The database also rejects a case that references another tenant's investigation. |
| Duplicate and concurrent requests | Same-key replay, changed-payload conflict, new-key-same-investigation conflict, and 8 simultaneous identical requests resulting in exactly one row and one notification. |
| Notification failure | The case is still created and returned, with `notificationStatus` = `FAILED`. |
| Validation and security | Missing, malformed or unknown tokens, bad bodies, bad ids, bad pagination parameters, missing idempotency key. |
| Safe logging | Account numbers are masked in logs (`****1001`). Tokens and payment tokens are never logged. |

Integration tests run against real PostgreSQL through Testcontainers, not an in-memory database, so constraints and concurrency behave as in production.

## Architecture decisions

**One core service plus a separate mock provider.** The brief asks for "a microservice". `atlas-assist` is a real microservice: a narrow business capability, its own database, its own deployable image and a documented API. Splitting accounts, investigations and cases into separate services would not help the requirements and would hurt them. Creating a case from an investigation needs one transaction and one unique constraint. Tenant isolation would have to be enforced three times. Idempotency would turn into distributed-transaction (saga) territory. The one boundary that is naturally separate is the external world, so the payment provider and notification hook run as their own service and are reached over real HTTP. That makes timeouts and outages real failures rather than simulated exceptions.

**Deliberately not added:** API gateway, service registry, config server, Spring Boot Admin, message broker, circuit-breaker library, distributed tracing. With one core service and one mock dependency they add operational weight without solving a problem this system has. If it grew to several services, a gateway for shared authentication and service discovery would come first.

**Tenant isolation, end to end.**
- The tenant comes only from the bearer token and is never read from the body, path or query.
- A servlet filter validates the token (constant-time comparison) and stores the tenant in a `ThreadLocal`, cleared in a `finally` block. Services receive the tenant as an explicit parameter and never touch web classes.
- Repositories extend the bare `Repository` interface, not `JpaRepository`, so a tenant-blind `findById` cannot be called by accident. Every method includes the tenant.
- The same account number can exist in two tenants (`UNIQUE (tenant_id, account_number)`).
- A composite foreign key `(investigation_id, tenant_id)` makes the database itself refuse a case that points at another tenant's investigation.
- Another tenant's resource returns `404` with the same message as a truly missing one, so existence is not leaked.

**No database connection held during HTTP calls.** The investigation and case-creation service methods are not `@Transactional`. A slow provider cannot exhaust the connection pool, and after a unique violation the "re-read the winner" step runs in a fresh transaction (a violation aborts a PostgreSQL transaction).

**Notifications are best effort, after the commit.** A failed notification marks the case `FAILED` and logs a warning. It never rolls back or hides the case.

**Data and migrations.** Flyway owns the schema (`ddl-auto: validate`). Constraints do real work: `CHECK` on enums, `NOT NULL` on tenant columns, a check tying `case_eligible` to a case type, and the unique and foreign keys above. Demo data is its own migration.

**Safe logging and errors.** Account numbers are masked, secrets are never logged, one error shape is used everywhere, and `500` responses never expose exception messages or stack traces.

**Configuration through environment variables** with local defaults, so Docker Compose can override everything without code changes.

## Tradeoffs and known limitations

| Choice | Why | What I would change for production |
|---|---|---|
| Static demo tokens checked by a small filter, no Spring Security | The brief asks for two predefined tokens. This keeps the scope small and easy to explain. | JWT or OAuth2 with Spring Security, token rotation, secrets in a secret manager |
| `200` with `PROVIDER_UNAVAILABLE` instead of `503` | It is a business result the agent must be told about, and it is the simplest contract for a future voice client. | A `503` with `Retry-After` is also defensible. Pick one in the API contract. |
| `404` rather than `403` for another tenant's resource | Avoids leaking which ids exist | Same |
| Case creation uses the stored investigation result and does not re-query the provider | Deterministic, fast, and no second network call inside case creation | Add a freshness window or re-check for very old investigations |
| Notification is sent after the commit, with no outbox | Simple, and failure handling is visible and tested | If the process crashes between commit and notify, the status stays `PENDING`. A transactional outbox with a retry worker would fix it. |
| Payment token is returned but never stored | Avoids keeping a secret we do not need | Same |
| Offset pagination | Simple and enough for the brief | Keyset pagination for large datasets |
| Every investigation request is stored, even repeats of the same reference | Keeps an audit trail and keeps the flow simple | De-duplicate or expire old investigations |
| One provider call per investigation, no automatic retry | The agent is told to retry, which keeps latency bounded | A bounded retry with backoff, or a circuit breaker |
| `ThreadLocal` tenant context | Simple with a thread-per-request servlet model | Pass the tenant explicitly if moving to virtual threads or reactive code |
| No rate limiting | Out of scope | Per-tenant limits at a gateway |

## Bonus: voice assistant

Not implemented. The core backend was prioritized, as the brief asks. The planned shape: a caller dials a local Asterisk extension from Zoiper, Asterisk streams audio to a small bridge service, and the bridge talks to an AI voice provider (credentials from environment variables). The bridge would call the existing REST API with a server-configured tenant token, never trusting spoken account details as authentication, ask for confirmation before creating a case, reuse the same idempotency rules, and say so plainly when speech is unclear or the provider is unavailable instead of inventing a result.

## Use of AI tools

I used an AI assistant (Claude) throughout this assignment, mainly as a pairing
and learning aid since I was new to building microservices:

- **Design:** discussing the architecture options and tradeoffs (one core service
  plus a separate mock provider, versus splitting everything). I made the final
  decisions, which are recorded in "Architecture decisions".
- **Code and tests:** it drafted much of the code and the test suites, which I
  typed in, ran, read and adjusted.
- **Debugging:** it helped diagnose failures (a Spring test configuration issue,
  a test compile error, and a network failure during the Docker build).
- **Documentation:** it helped draft this README.

What I did myself: ran the full test suite and the smoke test against the Docker
stack, verified behavior by hand with the sample requests, reviewed each file, and
went through the code line by line so that I can explain it, including the
tenant isolation, idempotency and error-handling decisions.