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

Set these environment variables before starting the application:

| Variable | Description |
| --- | --- |
| `DB_URL` | `jdbc:postgresql://localhost:5432/wiremit_transfer_db` |
| `DB_USERNAME` | Database username |
| `DB_PASSWORD` | Database password |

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

## Development status

The repository contains the application bootstrap, database schema, sample data,
and reporting queries. Transfer endpoints, application business logic, automated
application tests, and container configuration have not yet been implemented.
