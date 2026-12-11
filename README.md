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
| `DB_URL` | PostgreSQL JDBC URL, such as `jdbc:postgresql://localhost:5432/wiremit` |
| `DB_USERNAME` | Database username |
| `DB_PASSWORD` | Database password |

The application validates the database schema on startup and does not create or
modify it. Schema migrations must be supplied before persistence features are used.

## Development status

The repository currently contains the application bootstrap and database
configuration. Transfer endpoints, business logic, schema migrations, and automated
tests have not yet been implemented.
