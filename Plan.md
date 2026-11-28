# Pokémon Team Builder — Portfolio Project Quick Guide

> **Purpose**: A junior/mid-level full-stack Java + React portfolio project using PokeAPI. Built as a **learning-first** project: every decision, every error, every "I didn't understand this" gets written down here so future-you can trace what went wrong and when.

---

## I. Core Features & Backend Skills

Features are ranked by backend learning value. **Battle simulation and team sharing are the last step — optional.** Everything else builds the foundation.

| # | Feature | Backend Skills | Difficulty | Priority |
|---|---------|----------------|------------|----------|
| 1 | Pokémon search + detail page (proxy PokeAPI) | REST client, DTO mapping, exception handling | Low | **Must build** |
| 2 | PokeAPI response caching in PostgreSQL | JPA entity design, cache invalidation, performance awareness | Medium | **Must build (core differentiator)** |
| 3 | User registration/login + save teams | Spring Security basics, JWT or Session | Medium | **Build (elevates project to "user system")** |
| 4 | Team CRUD (create, add/remove Pokémon, limit 6) | JPA one-to-many/many-to-one, validation annotations, transactions | Medium | **Must build** |
| 5 | Pagination + filtering (by type/region) | Spring Data JPA pagination | Low | Bonus |
| 6 | Team sharing (public/private) | Permission checks, query design | Low-Medium | **Optional (last step)** |
| 7 | Simple battle simulation (stat-based) | Business logic abstraction | Medium | **Optional (last step)** |

**PokeAPI data to use**: the `pokemon` endpoint (stats, types, sprites) plus `ability`/`move` for detail pages.

---

## II. Technology Stack — Selection & Pros/Cons

### Backend

| Technology | Version/Choice | Pros | Cons |
|------------|----------------|------|------|
| **Spring Boot** | **Latest stable (3.x)** | Largest ecosystem, most job postings, JPA/Security integration | Slower startup, higher memory than Quarkus |
| **Spring Data JPA** | Default | Standard for CRUD, automatic table creation, relationship mapping | Watch out for N+1, not ideal for high-concurrency |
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
poke-team-builder/
├── backend/
│   ├── src/main/java/com/yourname/poketeam/
│   │   ├── config/          # Security, CORS, RestClient config
│   │   ├── controller/      # REST endpoints
│   │   ├── service/         # Business logic
│   │   ├── repository/      # JPA repositories
│   │   ├── model/           # JPA entities
│   │   ├── dto/             # Request/Response records
│   │   └── client/          # PokeAPI client
│   ├── src/main/resources/
│   │   ├── application.yml
│   │   └── db/changelog/    # Liquibase changelogs
│   ├── pom.xml
│   └── Dockerfile
├── frontend/
│   ├── src/
│   │   ├── api/             # axios instance + query functions
│   │   ├── components/
│   │   ├── pages/
│   │   ├── hooks/
│   │   └── types/           # TypeScript types
│   ├── package.json
│   └── vite.config.ts
├── docker-compose.yml       # Local PostgreSQL
├── .env.example
├── LEARNING_LOG.md          # ← see Section VIII
└── README.md
```

**Backend package structure**: organize by **feature/domain** (`team/`, `pokemon/`, `user/`), each module containing its own controller/service/repository. Scales better than pure layering.

---

## IV. Data Model (Core Entities)

```
User (id, username, password_hash, created_at)
  └── Team (id, name, user_id FK, is_public, created_at)
        └── TeamPokemon (id, team_id FK, pokemon_id, pokemon_name, slot_order)
              └── (pokemon_id references PokemonCache)

PokemonCache (id, pokeapi_id UNIQUE, name, sprite_url, types_json, stats_json, cached_at)
```

**Key design decisions** (write these down in LEARNING_LOG — they're interview answers):
- **TeamPokemon** does not FK directly to `PokemonCache`; store `pokemon_id` + redundant `pokemon_name` so display never breaks if cache is cleared.
- **PokemonCache** stores raw JSON snapshots of PokeAPI responses, with `cached_at` for TTL checks.
- Team limit of 6 is enforced at the **Service layer** (not a DB constraint — easier to maintain and test).

---

## V. Development Order (Skeleton First, Then Iterate)

| Week | Focus | Deliverable |
|------|-------|-------------|
| **1** | Backend skeleton + PokeAPI proxy | Spring Initializr (Web, JPA, PostgreSQL, Validation, Lombok). `GET /api/pokemon/{name}` → calls PokeAPI → returns simplified DTO. Add `PokemonCache`: check cache first, write on miss. |
| **2** | User + Team CRUD | Spring Security basic auth (or JWT). Team entity + JPA relationships. `POST /api/teams`, `GET /api/teams`, `POST /api/teams/{id}/pokemon`. |
| **3** | Frontend skeleton | Vite + React Router + TanStack Query. Pokémon search page (calls *your* backend, not PokeAPI). Team editor page (add/remove, limit 6). |
| **4** | Deployment + README | Dockerfile → Render. Vercel frontend. README: live link, screenshots, tech decisions, "what I'd improve." |
| **Later** | Optional features | Team sharing (public/private), battle simulation. |

> **Rule**: Make "search → cache → display" work end-to-end before layering on complexity.

---

## VI. How to Use as a Portfolio

Recruiters/interviewers look at three things: **code cleanliness, documentation clarity, and whether you can explain trade-offs.**

- **README first screen**: one-sentence description, live link (note cold start), 2–3 screenshots.
- **"Technical decision" paragraph**: e.g., "Why I cache PokeAPI data in PostgreSQL instead of calling it every time."
- **Commit history looks like a work log**: small commits, meaningful messages (`add team capacity validation`, `cache pokemon stats in postgres`).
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
### 2026-11-27 — Adding PokemonCache
- **What I did**: Added a JPA entity to store PokeAPI responses, checked cache before each request.
- **What I didn't understand**: What @Transactional actually does; whether save() flushes immediately.
- **What went wrong**: Duplicate rows inserted because I checked cache by name, not by pokeapi_id.
- **What I learned / will do differently**: Unique constraint on pokeapi_id; @Transactional boundaries matter when service calls repository twice.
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
- [ ] `CONTEXT.md` written: define "User", "Team", "Pokémon", "Cache" in your own words
- [ ] Local PostgreSQL running via `docker-compose.yml`
- [ ] One test table + one JPA repository verified working
- [ ] `LEARNING_LOG.md` created with the four sections above
- [ ] GitHub repo initialized with `.gitignore` (Java + Node), README stub
- [ ] Run `/grill-with-docs` once against your skeleton + CONTEXT.md to surface fuzzy decisions

---

*Last updated: 2026-11-27*