# Cosmo Cats Marketplace

Spring Boot 3 (Java 21, Gradle) project for the KPI Java Web course.
Products and categories are stored in PostgreSQL; the schema and seed data are managed by Liquibase.

## Requirements

- JDK 17+ to run Gradle. The build compiles and tests with a Java 21 toolchain;
  if no JDK 21 is installed, Gradle downloads one automatically.
- Docker (with Docker Compose): for the local database and for the tests (Testcontainers).

## Run

1. Start PostgreSQL:

   ```bash
   docker compose up -d
   ```

   This starts `postgres:17-alpine` on `localhost:5432` with database, user and password `cosmocats`.
   Data is kept in the `cosmo-cats-data` volume; `docker compose down -v` deletes it.

2. Start the app:

   ```bash
   ./gradlew bootRun
   ```

   The app starts on http://localhost:8080. On startup Liquibase creates the tables and loads the
   seed data (categories 1-3 and five products). Hibernate only validates the schema
   (`spring.jpa.hibernate.ddl-auto=validate`), it never changes it.

To use another database, set these environment variables (defaults in brackets):

| Variable      | Default                                       |
|---------------|-----------------------------------------------|
| `DB_URL`      | `jdbc:postgresql://localhost:5432/cosmocats`  |
| `DB_USERNAME` | `cosmocats`                                   |
| `DB_PASSWORD` | `cosmocats`                                   |

## Database migrations

Changelogs live in `src/main/resources/db/changelog/` (`db.changelog-master.yaml` includes the files
in `changes/` in order). Never edit a changeset that has already been applied: add a new file instead.

## Test

Docker must be running: the tests start their own throw-away PostgreSQL with Testcontainers,
so `docker compose` is not needed for them.

```bash
./gradlew test               # unit, repository and context tests, plus the *IT integration tests
./gradlew integrationTest    # only the *IT integration tests
./gradlew build              # compile, all tests, coverage check (at least 80% of lines per file)
```

Reports: `build/reports/tests/test/index.html`, `build/reports/tests/integrationTest/index.html`
and coverage in `build/reports/coverage/index.html`.
