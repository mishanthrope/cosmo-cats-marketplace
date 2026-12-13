# Cosmo Cats Marketplace

Spring Boot 3 (Java 21, Gradle) project for the KPI Java Web course.
Products and categories are stored in PostgreSQL; the schema and seed data are managed by Liquibase.

## Requirements

- JDK 17+ to run Gradle. The build compiles and tests with a Java 21 toolchain;
  if no JDK 21 is installed, Gradle downloads one automatically.
- Docker (with Docker Compose): for the local database and for the tests (Testcontainers).

## Run

1. Start PostgreSQL and Keycloak:

   ```bash
   docker compose up -d
   ```

   This starts `postgres:17-alpine` on `localhost:5432` with database, user and password `cosmocats`,
   and Keycloak on `localhost:8180` (see [Security](#security)).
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

## Security

Every `/api/**` request needs one valid credential; without it the API answers `401` with an
RFC 9457 problem (`https://cosmo-cats.market/errors/unauthorized`). Paths outside `/api/` are denied
(`403`, `https://cosmo-cats.market/errors/forbidden`, for an authenticated caller).

| Credential | How to send it | Authenticated as |
|---|---|---|
| OAuth 2.0 access token (JWT) | `Authorization: Bearer <token>` | the token's subject, authorities `SCOPE_*` from the token |
| API key (machine clients) | `X-API-KEY: <key>` | `api-key-client`, authority `ROLE_API_CLIENT` |

The `X-API-KEY` filter runs before the bearer-token filter: no header → the JWT decides; a valid key →
authenticated; a wrong (or empty) key → `401` at once, even if a valid token is also sent.

### Keycloak (OAuth 2.0 authorization server)

`docker compose up -d` also starts Keycloak on http://localhost:8180 (admin console: `admin` / `admin`).
It imports the realm `cosmo-cats` from `keycloak/cosmo-cats-realm.json`: a confidential client
`cosmo-cats-client` (secret `cosmo-cats-local-secret`) with the client-credentials grant, whose tokens
carry the audience `cosmo-cats-api` that the app requires. Keycloak runs in dev mode and keeps
nothing between restarts. These secrets are for local development only.

The app fetches Keycloak's signing keys on the first request with a token, so it also starts while
Keycloak is down: until it is up, requests with a token get `503` (`https://cosmo-cats.market/errors/authentication-unavailable`)
while the API key keeps working.

Get a token and call the API (needs `jq`):

```bash
TOKEN=$(curl -s -d grant_type=client_credentials -d client_id=cosmo-cats-client \
  -d client_secret=cosmo-cats-local-secret \
  http://localhost:8180/realms/cosmo-cats/protocol/openid-connect/token | jq -r .access_token)

curl -i -H "Authorization: Bearer $TOKEN" http://localhost:8080/api/products
```

Or with the API key:

```bash
curl -i -H "X-API-KEY: local-dev-cosmo-cats-api-key" http://localhost:8080/api/products
```

| Variable | Default |
|---|---|
| `OAUTH2_ISSUER_URI` | `http://localhost:8180/realms/cosmo-cats` |
| `OAUTH2_JWK_SET_URI` | `http://localhost:8180/realms/cosmo-cats/protocol/openid-connect/certs` |
| `OAUTH2_AUDIENCE` | `cosmo-cats-api` |
| `API_KEY` | `local-dev-cosmo-cats-api-key` (local only: set a long random value anywhere else) |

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
