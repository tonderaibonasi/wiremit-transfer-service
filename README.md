# Wiremit Transfer Service

USD transfers API built with Java 21, Spring Boot, and PostgreSQL 17.

## Start with Docker

Install Docker with Compose and start Docker Desktop if using Windows. On a new
checkout, copy `.env.example` to `.env` from the repository root:

```powershell
Copy-Item .env.example .env
```

On Linux or macOS, use `cp .env.example .env`. Keep an existing configured `.env`
when restarting. Set `DB_PASSWORD` in `.env` to a local password, then start both
services with one command:

```sh
docker compose up --build --detach --wait
```

The API is available at `http://localhost:8080`. If that port is occupied, change
`API_PORT` in `.env` and use that port in the examples below. The first build runs
the automated tests. PostgreSQL loads `database/schema.sql`, followed by
`database/sample_data.sql`, when its data volume is first created. The API waits
for database readiness and validates the schema without modifying it.

Open `http://localhost:8080/` for the transfer dashboard. Customer and recipient
selectors, transfer history, status filters, live fee previews, and all three reports
use the backend API. The browser contains no sample records or fee calculation.
Cancel is available only when the API marks a transfer as cancellable. The dashboard
is served by Spring Boot, with local fonts and icons; no frontend build tool or
separate server is required.

```sh
docker compose ps
docker compose logs api
docker compose down
```

Stopping the stack preserves database data. Initialization scripts do not run
again on an existing volume. To remove the Compose database and start fresh, run
`docker compose down --volumes` before starting again. This deletes that stack's
data. The container database is separate from any PostgreSQL instance on your host.

## Configuration

`.env` is ignored by Git and excluded from the Docker build context.

| Variable | Purpose |
| --- | --- |
| `DB_NAME` | Compose database name; defaults to `wiremit_transfer_db` |
| `DB_USERNAME` | Compose database user; defaults to `wiremit` |
| `DB_PASSWORD` | Required database password; no default |
| `API_PORT` | Host API port; defaults to `8080` |
| `DB_URL` | JDBC URL for running the API outside Compose |

Compose supplies `DB_URL` using the database service name `db`. Changing credentials
in `.env` does not change credentials in an existing PostgreSQL volume.

## Tests and CI

With JDK 21 installed, run from `backend/`:

```sh
./mvnw clean verify
```

On Windows, use `.\mvnw.cmd clean verify`. No local Maven installation is needed.
The suite covers fee calculations and all five endpoints, including invalid input,
missing records, ownership, cancellation conflicts, ordering, and status filters.
The default integration tests use isolated H2 data and adapt PostgreSQL-specific
SQL syntax. Changes made by individual integration tests are rolled back.

To run the same suite against PostgreSQL, set `TEST_DB_URL`, `TEST_DB_USERNAME`, and
`TEST_DB_PASSWORD` for an empty, disposable test database. The tests initialize its
schema and sample data; do not point them at your application database.

GitHub Actions runs tests against H2 and PostgreSQL on every push and pull request,
then builds and starts the Compose stack and checks `/health`.

## API

| Method | Endpoint | Result |
| --- | --- | --- |
| GET | `/health` | 200 with `{"status":"ok"}`; 503 if the database is unavailable |
| POST | `/transfers` | 201 with a PENDING transfer and a Location header; 400 for invalid input |
| GET | `/transfers/{id}` | 200 with the transfer; 404 if missing |
| PATCH | `/transfers/{id}/cancel` | 200 if cancelled; 404 if missing; 409 unless PENDING |
| GET | `/customers/{id}/transfers` | Newest first; optional `?status=PENDING`; 404 if the customer is missing |
| GET | `/customers` | Customer dropdown data from the database |
| GET | `/customers/{id}/recipients` | Recipients belonging to the customer |
| GET | `/workspace/options` | Currency, amount limits, fee rule, and allowed statuses |
| POST | `/transfers/quote` | Fee and total for an `amount`, without saving a transfer |
| GET | `/reports/{type}` | Live `pending`, `monthly`, or `inactive` report |

Example in PowerShell using the sample customer and recipient:

```powershell
Invoke-RestMethod http://localhost:8080/health
$transfer = Invoke-RestMethod -Method Post -Uri http://localhost:8080/transfers `
    -ContentType 'application/json' `
    -Body '{"customerId":1,"recipientId":1,"amount":100.00}'
$transfer
Invoke-RestMethod "http://localhost:8080/transfers/$($transfer.id)"
try {
    Invoke-RestMethod -Method Post -Uri http://localhost:8080/transfers `
        -ContentType 'application/json' `
        -Body '{"customerId":1,"recipientId":1,"amount":9.99}' -ErrorAction Stop
} catch {
    Write-Output ("HTTP {0}" -f [int]$_.Exception.Response.StatusCode)
    Write-Output $_.ErrorDetails.Message
}
Invoke-RestMethod -Method Patch "http://localhost:8080/transfers/$($transfer.id)/cancel"
Invoke-RestMethod 'http://localhost:8080/customers/1/transfers?status=PENDING'
```

The valid request returns fee `3.00`, total `103.00`, and status `PENDING`.
The invalid request returns HTTP 400 with an amount validation message. Cancellation
returns status `CANCELLED`. Run the three reports below to complete the demonstration.

Amounts must be USD 10.00–1,000.00, with no fractions of a cent. The service
calculates a 3% fee with a USD 2.00 minimum, rounded half-up to two decimal places.
Trailing decimal zeros are accepted. Errors include a JSON `message`. Status
filters are uppercase: `PENDING`, `PAID`, `FAILED`, or `CANCELLED`. Empty results
return `[]`. Cancellation uses a transaction and a row lock; timestamp ties in
lists are ordered by ID descending.

## Database reports

Run all three reports against the Compose database:

```sh
docker compose exec db sh -c 'psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB" -f /queries.sql'
```

Reports use UTC calendar months. Monthly totals include all statuses and customers
with zero activity, ordered by total amount descending. "Never sent" means no
transfer records in any status. Pending transfers exactly one hour old are excluded
from the older-than-one-hour report. Sample data contains 3 fictional customers,
4 recipients, and 10 transfers covering all statuses and multiple dates.

## Run without Docker

Install JDK 21 and PostgreSQL, create an empty `wiremit_transfer_db`, then run
`database/schema.sql` and `database/sample_data.sql` in order using `psql`.
Set `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD`. The URL defaults to
`jdbc:postgresql://localhost:5432/wiremit_transfer_db` and username to `postgres`.
From `backend/`, run `./mvnw spring-boot:run` or `.\mvnw.cmd spring-boot:run` on Windows.

## Focus and next steps

The focus is backend correctness: exact monetary calculations, database constraints,
transactional cancellation, and automated tests. Next steps are versioned database
migrations, pagination for transfer history, and idempotency keys for transfer creation.
