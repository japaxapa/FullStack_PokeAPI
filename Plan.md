# Pokémon Team Builder — Portfolio Project Quick Guide

> **Purpose**: A junior/mid-level full-stack Java + React portfolio project using PokeAPI. Built as a **learning-first** project: every decision, every error, every "I didn't understand this" gets written down here so future-you can trace what went wrong and when.

---

## I. Core Features & Backend Skills

Features are ranked by backend learning value. **Battle simulation and team sharing are the last step — optional.** Team sharing is post-v1: v1 has no private-team concept (see `GLOSSARY.md` → *Team*). Everything else builds the foundation.

| # | Feature | Backend Skills | Difficulty | Priority |
|---|---------|----------------|------------|----------|
| 1 | Pokémon search + detail page (proxy PokeAPI) | REST client, DTO mapping, exception handling | Low | **Must build** |
| 2 | PokeAPI response caching in memory (Caffeine) | Cache design, TTL/eviction trade-offs, performance awareness | Medium | **Must build (core differentiator)** |
| 3 | User registration/login + save teams | Spring Security basics, form login (email + password) with a session | Medium | **Build (elevates project to "user system")** |
| 4 | Team CRUD (create, add/remove Pokémon, limit 6) | JPA one-to-many/many-to-one, validation annotations, transactions | Medium | **Must build** |
| 5 | Pagination + filtering (by type/region) | Spring Data JPA pagination | Low | Bonus |
| 6 | Team sharing (public/private) | Permission checks, query design | Low-Medium | **Optional (last step)** |
| 7 | Simple battle simulation (stat-based) | Business logic abstraction | Medium | **Optional (last step)** |

**PokeAPI data to use**: the `pokemon` endpoint, and only the fields we display — `id`, `name`, `types`, `sprite`. Everything else in the response (abilities, moves, stats) is ignored in v1 — see `GLOSSARY.md` → *Pokémon*.

---

## II. Technology Stack — Selection & Pros/Cons

### Backend

| Technology | Version/Choice | Pros | Cons |
|------------|----------------|------|------|
| **Spring Boot** | **4.x (repo is on 4.2)** | Largest ecosystem, most job postings, JPA/Security integration | Slower startup, higher memory than Quarkus |
| **Spring Data JPA** | Default | Standard for CRUD, relationship mapping, repository abstraction | Watch out for N+1, not ideal for high-concurrency |
| **Liquibase** | Default | Versioned DB migrations, reviewable changelogs, works well in teams | More verbose than Flyway; XML/YAML changelog learning curve |
| Quarkus | Not recommended | Fast startup, low memory | Fewer learning resources; overkill for portfolio |
| jOOQ / R2DBC | Not recommended | Type-safe SQL / reactive | Steep learning curve for a small project |

**Also recommended**: **Lombok** to reduce boilerplate (note: some teams avoid it due to IDE plugin issues). **Validation** (`spring-boot-starter-validation`) for request DTOs.

### Frontend

| Category | Recommended | Alternative | Avoid |
|----------|-------------|-------------|-------|
| Scaffolding | **Vite + React Router v7** | — | CRA (retired) |
| Language | **TypeScript** | — | Pure JS |
| UI components | **shadcn/ui + Tailwind** | Radix UI (fully custom) | Material UI (hard to escape default look) |
| Server state | **TanStack Query** | SWR (small projects) | Redux for API data |
| Global state | **Zustand** | — | Bare Context (verbose) |
| Forms | **React Hook Form + Zod** | — | Formik |
| HTTP | **axios** or ky | native fetch wrapper | Scattered raw fetch |
| Testing | **Vitest + React Testing Library** | — | Enzyme (abandoned) |

> For a junior/mid-level frontend portfolio, **clean component splitting, proper loading/error states, and responsive layout** matter more than stacking libraries.

### Database

**PostgreSQL**. For free hosting, see Section VII — note Render's free Postgres **expires after 30 days**, so plan accordingly.

---

## III. Project Skeleton Structure (Monorepo)

Single GitHub repository. Everything in one place so interviewers see the full stack at a glance.

```
PocketTamer/
├── backend/
│   ├── src/main/java/com/example/pocket_tamer/
│   │   ├── config/                 # Cross-cutting: Security, CORS, cache config
│   │   ├── pokemon/                # Feature: PokeAPI proxy (search + detail)
│   │   │   ├── client/             # PokeAPI REST client
│   │   │   ├── dto/                # Request/Response records
│   │   │   ├── PokemonController.java
│   │   │   └── PokemonService.java # no repository: Pokémon are never persisted
│   │   ├── team/                   # Feature: teams and their slots
│   │   │   ├── TeamController.java
│   │   │   ├── TeamService.java
│   │   │   ├── TeamRepository.java
│   │   │   ├── Team.java / TeamPokemon.java
│   │   │   └── dto/
│   │   └── user/                   # Feature: registration, login, session
│   │       ├── UserController.java
│   │       ├── UserService.java
│   │       ├── UserRepository.java
│   │       └── User.java
│   ├── src/main/resources/
│   │   ├── application.properties
│   │   └── db/changelog/           # Liquibase changelogs
│   ├── pom.xml
│   └── Dockerfile
├── frontend/
│   ├── src/
│   │   ├── api/                    # axios instance + query functions
│   │   ├── components/
│   │   ├── pages/
│   │   ├── hooks/
│   │   └── types/                  # TypeScript types
│   ├── package.json
│   └── vite.config.ts
├── docker-compose.yml              # Local PostgreSQL
├── .env.example
├── GLOSSARY.md                     # Shared vocabulary (User, Team, Pokémon, Cache)
├── LEARNING_LOG.md                 # ← see Section VIII
└── README.md
```

**Backend package structure**: organize by **feature/domain** (`team/`, `pokemon/`, `user/`), each module containing its own controller/service/repository. Scales better than pure layering. The tree above follows this rule. The layering alternative — top-level `controller/`, `service/`, `repository/`, `model/`, `dto/` — is the other way to draw it; pick one, don't mix both.

---

## IV. Data Model (Core Entities)

```
users              (id BIGINT PK, email UNIQUE, password_hash NULL, created_at)
  └── team              (id BIGINT PK, name, user_id FK → users, created_at)
        └── team_pokemon (id BIGINT PK, team_id FK → team, pokemon_api_id, position 0-5)
                          UNIQUE (team_id, position)
```

**Key design decisions** (write these down in LEARNING_LOG — they're interview answers):
- **Surrogate ids everywhere**: every table gets a database-generated `BIGINT` primary key. No UUIDs, no natural keys.
- **There is no `PokemonCache` table.** Pokémon are never persisted (`GLOSSARY.md` → *Pokémon*), so `team_pokemon.pokemon_api_id` is a plain column with **no FK**. PokeAPI responses are cached in memory with Caffeine instead (`GLOSSARY.md` → *Cache*).
- **`team_pokemon.position`** is 0–5 with `UNIQUE (team_id, position)`: the same Pokémon may sit at two different positions (duplicates allowed), never twice at the same one.
- **`team.name`** defaults to "New team" when the client omits it; sequential numbering was explicitly rejected.
- **`users.email`** is unique in the database, not just in the service. `password_hash` is nullable because a Google-only user may have no password.
- **Deleting a user cascades** and deletes their teams (DB-level `ON DELETE CASCADE`).
- Team limit of 6 is enforced at the **Service layer** (not a DB constraint — easier to maintain and test).

---

## V. Development Order (Skeleton First, Then Iterate)

| Week | Focus | Deliverable |
|------|-------|-------------|
| **1** | Backend skeleton + PokeAPI proxy | Spring Initializr (Web, JPA, PostgreSQL, Validation, Lombok). `GET /api/pokemon/{name}` → calls PokeAPI → returns simplified DTO. Add `@EnableCaching` + `@Cacheable` on the PokeAPI-calling method: read the cache first, populate on miss (Caffeine, 24h TTL). |
| **2** | User + Team CRUD | Spring Security **form login** (email + password) with an HTTP session — no basic auth, no JWT. The second login path, OAuth2 (Google), sits in the same filter chain but is deferred to a later phase (`GLOSSARY.md` → *User*). Team entity + JPA relationships. `POST /api/teams`, `GET /api/teams`, `POST /api/teams/{id}/pokemon`. |
| **3** | Frontend skeleton | Vite + React Router + TanStack Query. Pokémon search page (calls *your* backend, not PokeAPI). Team editor page (add/remove, limit 6). |
| **4** | Deployment + README | Dockerfile → Render. Vercel frontend. README: live link, screenshots, tech decisions, "what I'd improve." |
| **Later** | Optional features | Team sharing (public/private), battle simulation. |

> **Rule**: Make "search → cache → display" work end-to-end before layering on complexity.

---

## VI. How to Use as a Portfolio

Recruiters/interviewers look at three things: **code cleanliness, documentation clarity, and whether you can explain trade-offs.**

- **README first screen**: one-sentence description, live link (note cold start), 2–3 screenshots.
- **"Technical decision" paragraph**: e.g., "Why I cache PokeAPI responses in memory with Caffeine instead of calling it every time."
- **Commit history looks like a work log**: small commits, meaningful messages (`add team capacity validation`, `cache pokeapi responses in memory`).
- **Tests**: at least Service-layer unit tests + 1–2 React component tests.
- **Be ready to answer in interviews**: PokeAPI failure handling, cache expiration strategy, JPA N+1, where team limit is enforced.

---

## VII. Free Deployment (Current Free-Tier Reality)

| Service | Free Solution | Key Limitations |
|---------|---------------|-----------------|
| Frontend | **Vercel Hobby** | 100GB bandwidth/month — sufficient |
| Backend | **Render Free Web Service** | Sleeps after 15 min idle; ~1 min cold start |
| Database | **Supabase free tier** *(recommended)* | 500MB, no expiration |
| Database (alt) | Render Free Postgres | **Expires after 30 days** — not ideal for a persistent portfolio |
| Avoid | Railway ($1 credit/month), Fly.io (no true free tier) | Insufficient for a continuously running Java service |

**Plan**: backend on Render free, frontend on Vercel, DB on Supabase. Note in README: *"First visit may be slow (Render free tier cold start)."*

---

## VIII. Learning Log — How to Use This Project to Actually Learn

Since this is **portfolio + study project**, the learning log is not optional. It's the difference between "I built a thing" and "I understand the thing."

### What goes in `LEARNING_LOG.md`

For every non-trivial thing you do, write four short lines:

```markdown
### 2026-11-27 — Adding the PokeAPI response cache
- **What I did**: Added @EnableCaching and @Cacheable to the service method that calls PokeAPI; Caffeine spec (500 entries, 24h TTL) in application.properties.
- **What I didn't understand**: What Spring Cache keys on (the method args) and whether the cache survives a restart (it doesn't — it's in-memory).
- **What went wrong**: Normalized every key to the PokéAPI id, so "pikachu" and 25 stopped being separate entries.
- **What I learned / will do differently**: The key is whatever the caller passes — name and id stay separate, no normalization (rule now in GLOSSARY.md). Invalidation is time-based only in v1.
```

### Rules for the log

1. **Write the same day** — memory fades in 48 hours.
2. **Record confusion, not just success** — "I didn't understand X" is the most valuable entry.
3. **Record errors verbatim** — paste the actual exception, the actual SQL, the actual stack trace.
4. **Link to the commit** — every log entry references a commit hash so you can trace code ↔ reasoning.
5. **Review weekly** — every Sunday, read the week's entries and turn repeated confusions into a "concepts to study" list.

### Suggested log sections

- `## Concepts I still don't fully understand` (running list, checked off as you learn)
- `## Errors & fixes` (searchable by error message — future-you will thank present-you)
- `## Design decisions` (why X over Y — becomes interview answers)
- `## Things I'd do differently` (honest self-review, updated at end)

> **Portfolio tip**: A curated, honest `LEARNING_LOG.md` in the repo *is itself* a portfolio asset. It shows you reflect, debug systematically, and can articulate what you don't know — exactly what junior/mid-level interviewers look for. You can even link it from the README.

---

## IX. Quick Checklist Before You Start

- [ ] Spring Initializr project generated (Web, JPA, PostgreSQL, Validation, Lombok) and starts locally
- [ ] `GLOSSARY.md` written: define "User", "Team", "Pokémon", "Cache" in your own words
- [ ] Local PostgreSQL running via `docker-compose.yml`
- [ ] One test table + one JPA repository verified working
- [ ] `LEARNING_LOG.md` created with the four sections above
- [ ] GitHub repo initialized with `.gitignore` (Java + Node), README stub
- [ ] Run `/grill-with-docs` once against your skeleton + GLOSSARY.md to surface fuzzy decisions

---

*Last updated: 2026-12-10*