# CloudSpace Share — download permit reservations

Lab 1 of the CloudSpace cloud storage project. Each resource represents
one download permit for a restricted file link. Two users may
request the same permit concurrently, but only one can obtain an active reservation.
Cancellation releases the permit while preserving the reservation history.

## Stack and structure

Kotlin 2.4.10, JDK 21, Spring Boot 4.1.1, Gradle 9.8.0,
PostgreSQL 18, JdbcClient, Flyway, JUnit Jupiter.
Contract: [openapi.yaml](openapi.yaml), OpenAPI 3.1.

- `share` — controller, service, JDBC repository, models and errors.
- `common` — shared cursor pagination and its tests.

JdbcClient is used as required by the lab. Spring Data JPA
may be added later for other CloudSpace entities.

## Running from a fresh clone

Requirements: JDK 21, Docker with Compose, Bash (Linux/macOS or WSL), curl, unzip.

`gradlew` is a bootstrap script: if Gradle 9.8.0 is not installed,
it downloads the official distribution and verifies its SHA-256 checksum.
The first run requires access to dependency repositories.

```bash
git clone https://gitlab.com/yaroslav.galyushin/cloudspace-backend.git
cd cloudspace-backend
docker compose up -d --wait postgres
./gradlew bootRun
```


Flyway automatically applies V1 (preserved unchanged) and V2
(the `download_permits` and `download_reservations` tables). V2 seeds
three available permits: 1 — Coursework.docx, 2 — Budget.xlsx,
3 — Presentation.pptx.

By default, the server and database are accessible on loopback. Overrides: DB_URL,
DB_USER, DB_PASSWORD, PORT, BIND_ADDRESS.

## API

| Method and path | Success | Behavior |
| --- | --- | --- |
| POST /api/v1/download-reservations | 201 / 200 | New reservation or idempotent replay |
| GET /api/v1/download-reservations/{id} | 200 | Read a reservation, including cancelled ones |
| GET /api/v1/download-reservations | 200 | status and permitId filters; afterId and size pagination |
| POST /api/v1/download-reservations/{id}/cancellations | 200 | Cancel and release the permit |

Errors use Spring ProblemDetail and `application/problem+json` with the fields
type, title, status, detail, instance. Problem types use the prefix
`urn:cloudspace:problem:`: invalid-request (400), permit-not-found and
reservation-not-found (404), permit-busy, idempotency-conflict and
already-cancelled (409), internal-error (500). Internal error
details are available only in the application log.

Results are sorted by id ASC. First page: afterId=0; next page:
afterId=nextAfterId, retaining the filters and page size. Size ranges from 1 to 100,
defaulting to 20. The query fetches size+1 rows; hasNext=false and
nextAfterId=null indicate the end of the list.

## Concurrent access

The partial unique index `uq_download_reservations_active_permit`
on permit_id for ACTIVE rows guarantees at most one active reservation.
It also works across multiple application instances. Cancellation uses an atomic
UPDATE ... WHERE status='ACTIVE' RETURNING ... .

The foreign key `fk_download_reservations_permit` allows the application
to return 404 for an unknown permit based on SQLSTATE 23503 and the constraint name; violation of the partial
unique index (SQLSTATE 23505) returns 409 for a busy permit. SQL uses named parameters.

`uq_download_reservations_request_key` ensures idempotency:
the same UUID and permitId/userEmail return 200, Location and the reservation
in its current state; the same UUID with different data returns 409.
A failed attempt that creates no reservation does not consume the key.

## Verification

```bash
./gradlew test
npx --yes @redocly/cli@2.64.1 lint --extends spec openapi.yaml
```

PageTest contains four JUnit tests without Spring or a database: next
page, full final page, invalid sizes and empty page.

In IntelliJ IDEA, you can also run `PageTest` directly or use the Gradle `test` task.

## Manual HTTP verification

Start PostgreSQL and Spring Boot as described above. Use a clean test database with three available permits. Open [reservations.http](http/reservations.http) in IntelliJ IDEA and run individual requests using the green run icons. Do not run the entire file at once: the second scenario requires an application restart. The HTTP client stores reservation IDs automatically.

### 1. Creation and cancellation (permitId=1)

Open [reservations.http](http/reservations.http) in IntelliJ IDEA and run the first scenario in order. Verify status codes, Location, IDs, reservation status and the ability to reserve the released permit. For errors, check Content-Type application/problem+json and the fields type, title, status, detail, instance.

### 2. Persistence (permitId=2)

Create a reservation and record its ID and response body. Stop and restart only Spring Boot without deleting the database. Run the GET request in the second scenario: the ID, data and status must remain unchanged.

### 3. Concurrent access (permitId=3)

For parallel requests, use the built-in curl --parallel mode. With the application running, execute the following command in a separate terminal (use curl.exe on Windows):

```bash
curl --parallel --parallel-immediate -i \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: 33333333-3333-4333-8333-333333333333" \
  --data '{"permitId":3,"userEmail":"alice@example.com"}' \
  http://localhost:8080/api/v1/download-reservations \
  --next -i \
  -H "Content-Type: application/json" \
  -H "Idempotency-Key: 44444444-4444-4444-8444-444444444444" \
  --data '{"permitId":3,"userEmail":"bob@example.com"}' \
  http://localhost:8080/api/v1/download-reservations
```

The command is intended for Bash. Expect one 201 and one 409. Run the final GET in [reservations.http](http/reservations.http): exactly one active reservation must exist, with the winner's ID. Parallel submission does not guarantee overlapping server transactions, but reproduces concurrent requests without a script. The [race-a.http](http/race-a.http) and [race-b.http](http/race-b.http) files are also provided for inspecting individual requests; sequential execution is not a substitute for parallel execution.

Fixed keys are intended for one run on a clean database. Reusing a key returns the existing reservation.

## CI/CD

[GiHLab CI — pipeline history](TOBEADDED).

The configuration validates OpenAPI, runs `./gradlew test` and publishes
a JUnit report. HTTP scenarios are checked manually.

