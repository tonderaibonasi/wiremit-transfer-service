# Wiremit Transfer Service

Spring Boot backend for a USD money transfer service, using Java 21 and PostgreSQL.

## Requirements

- JDK 21
- PostgreSQL for running the application

## Build

From `backend/`, run:

```sh
./mvnw clean verify
```

On Windows, use `mvnw.cmd clean verify`.

## Configuration

Database settings are read from environment variables:

| Variable | Description |
| --- | --- |
| `DB_URL` | Defaults to `jdbc:postgresql://localhost:5432/wiremit_transfer_db` |
| `DB_USERNAME` | Defaults to `postgres` |
| `DB_PASSWORD` | Required database password |

The application validates the database schema on startup and does not create or
modify it.

## Database

Create an empty PostgreSQL database named `wiremit_transfer_db`. From the repository
root, run the scripts in order, replacing `postgres` with your database username:

```sh
psql -X -v ON_ERROR_STOP=1 -h localhost -p 5432 -U postgres -d wiremit_transfer_db -f database/schema.sql
psql -X -v ON_ERROR_STOP=1 -h localhost -p 5432 -U postgres -d wiremit_transfer_db -f database/sample_data.sql
psql -X -v ON_ERROR_STOP=1 -h localhost -p 5432 -U postgres -d wiremit_transfer_db -f database/queries.sql
```

These are one-time initialization scripts for an empty database. The sample data
contains fictional names, three customers, four recipients, and ten transfers.
One customer has no transfers so the final query returns a result.

Monetary values use exact decimal types in USD. Fees are rounded to two decimal
places, with half-cent ties rounded up, and totals must equal amount plus fee.
A transfer's recipient must belong to its customer.

Reports use UTC calendar months. Monthly totals include every status and show zero
for customers with no transfers that month, ordered by total amount descending.
"Never sent a transfer" means no transfer records in any status. Pending transfers
exactly one hour old are excluded from the older-than-one-hour report.

## Fee calculation

`FeeCalculator` calculates 3% of the transfer amount with a USD 2.00 minimum,
returning two decimal places using half-up rounding. It accepts amounts from
USD 10.00 through USD 1,000.00 and rejects missing amounts or fractions of a cent.
Trailing zeros beyond two decimal places are accepted because they do not change
the monetary value.

Run the unit tests from `backend/`:

```sh
./mvnw test
```

On Windows, use `mvnw.cmd test`. Fee tests cover the five required examples,
rounding boundaries, and invalid amounts.

## API

After initializing PostgreSQL, start the application from `backend/`. In PowerShell:

```powershell
$env:DB_PASSWORD = '<your database password>'
.\mvnw.cmd spring-boot:run
```

On Linux or macOS, set `DB_PASSWORD` and run `./mvnw spring-boot:run`.
The default address is `http://localhost:8080`.

| Method | Endpoint | Result |
| --- | --- | --- |
| GET | `/health` | 200 with `{"status":"ok"}`; 503 if the database is unavailable |
| POST | `/transfers` | 201 with the saved PENDING transfer and a Location header |
| GET | `/transfers/{id}` | 200 with the transfer; 404 if missing |
| PATCH | `/transfers/{id}/cancel` | 200 with the cancelled transfer; 404 if missing; 409 unless PENDING |
| GET | `/customers/{id}/transfers` | 200 with transfers newest first; 404 if the customer is missing |

Create a transfer using the sample customer and recipient:

```powershell
$transfer = Invoke-RestMethod -Method Post -Uri http://localhost:8080/transfers `
    -ContentType 'application/json' `
    -Body '{"customerId":1,"recipientId":1,"amount":100.00}'
$transfer
Invoke-RestMethod "http://localhost:8080/transfers/$($transfer.id)"
Invoke-RestMethod -Method Patch "http://localhost:8080/transfers/$($transfer.id)/cancel"
Invoke-RestMethod 'http://localhost:8080/customers/1/transfers?status=PENDING'
```

The create request accepts only the customer ID, recipient ID, and amount. The
service calculates the fee and total and assigns the status and creation time.
Invalid input returns 400 with a JSON `message`. Status filters are uppercase:
`PENDING`, `PAID`, `FAILED`, or `CANCELLED`. An existing customer with no matching
transfers receives an empty list. Equal creation times are ordered by ID descending.
Cancellation runs in a transaction with a database row lock.

## API tests

Run `./mvnw clean verify` (Windows: `.\mvnw.cmd clean verify`) from `backend/`.
The default tests use an isolated H2 database with the Task 1 schema and sample
data, adapting PostgreSQL-specific SQL syntax for H2. Requests run
through the controllers, validation, services, and JPA repositories. Each test's
data changes are rolled back. Database failure responses are tested separately.

To run the same tests against PostgreSQL, set `TEST_DB_URL`, `TEST_DB_USERNAME`,
and `TEST_DB_PASSWORD` to an empty, disposable test database before running Maven.
The tests initialize its schema and sample data. Do not use the application database
for these settings. CI runs the suite against both H2 and PostgreSQL 17.

## Development status

The repository contains the application bootstrap, database schema, sample data,
reporting queries, fee calculation, and all five API endpoints with automated tests.
Container configuration has not yet been implemented.
