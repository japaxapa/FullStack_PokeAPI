# PocketTamer

A full-stack Pokémon team builder. Users look up Pokémon via
[PokéAPI](https://pokeapi.co/), build teams of up to six, and (eventually)
compare teams against each other. Pokémon data is cached locally per PokéAPI's
fair-use policy; teams are stored in PostgreSQL.

> **Status:** early scaffold. The backend skeleton, PostgreSQL via Docker, and
> JPA plumbing are verified working. No features (endpoints, entities, auth,
> frontend) are implemented yet.

## Stack

| Area | Technologies |
| --- | --- |
| Language | Java 25 |
| Framework | Spring Boot 4.2 |
| Web | Spring MVC |
| Persistence | Spring Data JPA, PostgreSQL 16 |
| Migrations | Liquibase (YAML changelogs under `backend/src/main/resources/db/changelog/`) |
| Validation | Spring Boot Validation |
| Caching | Spring Cache, Caffeine (planned — not yet wired) |
| Boilerplate reduction | Lombok |
| Build | Maven (wrapper committed) |
| Testing | JUnit 5, Spring Boot Test |
| Infra | Docker Compose (Postgres) |

## Project layout

```text
PocketTamer/
├── backend/               Spring Boot application
├── frontend/              (empty — will be scaffolded)
├── CONTEXT.md             Domain vocabulary (User, Team, Pokémon, Cache)
├── LEARNING_LOG.md        Per-session learning notes
├── Plan.md                Product roadmap and development plan
├── docker-compose.yml     PostgreSQL for local dev
├── .gitignore
└── README.md
```

## Getting started

### Prerequisites

- Java 25+
- Docker Desktop (with WSL2 backend on Windows)

### Run locally

```bash
# 1. Start PostgreSQL
docker compose up -d

# 2. Start the backend
cd backend
./mvnw spring-boot:run        # Windows: .\mvnw.cmd spring-boot:run
```

The backend starts on `http://localhost:8081`. The root path returns a whitelabel
404 until the first controller is added — that's expected.

### Stop PostgreSQL

```bash
docker compose down           # keep data
docker compose down -v        # wipe data
```

`-v` also drops the Liquibase history (`databasechangelog`), so the next app
start re-applies every changeset from scratch. That is how a fresh environment
is verified — a database that has been running for weeks proves nothing about
whether migrations still apply cleanly.

### Run tests

```bash
cd backend
./mvnw test                   # Windows: .\mvnw.cmd test
```

Requires PostgreSQL to be running (`docker compose up -d`): the Spring context
boots against the real database, so tests fail without it.

No feature-level tests exist yet.

## Documentation

- [`CONTEXT.md`](./CONTEXT.md) — what "User", "Team", "Pokémon", "Cache" mean
- [`Plan.md`](./Plan.md) — proposed architecture and development sequence
- [`LEARNING_LOG.md`](./LEARNING_LOG.md) — per-session notes on what was built and learned

## License

TBD.