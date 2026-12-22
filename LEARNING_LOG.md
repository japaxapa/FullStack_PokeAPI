# LEARNING LOG

## 2026-12-02 — Initial setup (issues 1–5)

### What I built

This is the start of a project created to be able to run using opencode and an AI
model. The first part was configuring the project and folder structure: I split
the repo into `frontend/` and `backend/`, then created the backend config and files.

The restructure into a monorepo was deliberate. Some files are used by both sides
(README, GLOSSARY, docker-compose), and there's a real need to keep frontend files
separate from backend files without losing the shared root.

Next I wrote `GLOSSARY.md` (then called `CONTEXT.md`), a simple vocabulary file defining the core terms (User,
Team, Pokémon, Cache). It's short, but it pins down real decisions I'd otherwise
forget or contradict later: users authenticate and may sign up via Google (matched
by email, not duplicated), each user can have multiple teams, a team allows
duplicate Pokémon, Pokémon themselves are read-only species (no instances, no
leveling), and a cache is required by PokéAPI's fair-use rules.

Then I set up PostgreSQL via `docker-compose.yml` and configured the Spring
datasource to talk to it. The verification was `docker compose exec db psql ...
-c "\dt"`, which returned "Did not find any relations." That empty result actually
proved three things at once: Docker can exec into the container, `psql`
authenticates with the configured credentials, and the database exists and is
queryable. Empty is the correct outcome for a fresh DB.

Finally I proved the full JPA stack with a throwaway `TestEntity` + repository +
`@SpringBootTest` test. The log line `Hibernate: insert into test_entity (name)
values (?)` is the proof: Hibernate generated SQL from the entity and executed it
against Postgres. Two separate proofs, actually — the table *existing* is
Hibernate's DDL, and the insert is the repository *using* it. After the test
passed, I deleted the entity, repository, and test, and dropped the table
manually. Keeping a working test entity would have meant dead code plus an orphan
table in the DB with no matching entity, which future-me would have to reverse-
engineer. (`ddl-auto=update` does not "create every time" — it creates only if
missing; the real cost of keeping it is the orphan table, not repeated DDL.)

### What I learned

- **Annotations are metadata, not behavior.** `@Entity`, `@Cacheable`,
  `@SpringBootApplication` do nothing by themselves. Something has to read them
  and act. For `@Entity`, that reader is Hibernate at startup; for
  `@SpringBootApplication`, it's Spring Boot; for `@Autowired`, it's Spring's
  dependency-injection container.

- **`@Autowired` is dependency injection.** The Spring container already built
  the object (e.g. the generated repository implementation, which has no
  user-written implementation class), and `@Autowired` asks for it. I used field
  injection in the test, but real code should prefer constructor injection
  because it makes dependencies explicit and `final`.

- **`@Cacheable` works through a proxy, and that explains its main pitfall.**
  Spring wraps the bean in a proxy; the proxy checks the cache before delegating.
  Calling the method from *inside the same class* (`this.getPokemon(...)`) bypasses
  the proxy, so the cache never runs. That's "self-invocation."

- **`ddl-auto=update` reconciles entities against the DB.** On each startup,
  Hibernate compares each `@Entity` to its table and issues `CREATE TABLE` /
  `ALTER TABLE` to match. It cannot tell a rename from a drop-plus-add, so a
  field rename loses data. That's why it's dev-only; prod uses explicit
  migrations.

- **Docker Compose beats a direct install for this.** Reproducible version
  (`postgres:16-alpine`, never `latest`), isolated from the Windows install, and
  disposable (`down -v` resets). The named volume persists data across restarts
  without me managing files by hand.

- **Warnings are not errors.** The Mockito warning ("self-attaching to enable the
  inline-mock-maker") is about Mockito dynamically loading a ByteBuddy agent; it
  will become an error in a future JDK, but today it's informational and did not
  affect the test. The test passed because it didn't actually use Mockito — the
  starter brought it in, and the test framework initialized it.

### What confused me / what I still don't understand

- **Dependency injection, beyond the one-line definition.** I get that Spring
  builds and manages objects and `@Autowired` asks for one. I do *not* yet have a
  feel for constructor injection vs. field injection, or when a bean needs an
  interface vs. a concrete class. Needs reading before I write the first
  `@Service` / `@Controller`.

- **Self-invocation in practice.** I understand the mechanism (no proxy = no
  cache). I don't yet know *when* I'll hit it, or what the cleanest fix is
  (inject the bean into itself vs. split it out). Watch for it when building the
  Pokémon service.

- **`@Transactional` and `@SpringBootTest`.** I know they made the test pass, and
  I know `@Transactional` on a test rolls back the insert so the DB stays clean.
  I do *not* understand when to reach for `@Transactional` on a service method,
  or when to use a slice test (`@DataJpaTest`) instead of the full
  `@SpringBootTest`. Needs reading before the first real test.

- **`@Data` on JPA entities is a mild footgun, and I only half-understand why.**
  Lombok generates `equals`/`hashCode` over all fields including `id`. An entity
  has `id == null` before persist and non-null after, so "same row" can be
  unequal-then-equal, breaking `Set` behavior and dirty-checking. Convention:
  use `@Getter`/`@Setter` and hand-write `equals`/`hashCode` on `id` only.

- **The meta-confusion: the surface area is huge.** Maven libraries, Spring
  annotations, Hibernate behavior, Docker, Lombok — each has its own vocabulary.
  It feels like you need to absorb all of it before using any of it. This is
  probably unavoidable at the start; the log is how I keep track of what's
  actually solid vs. what I nodded along to.

### What I'd do differently

**Differently:**
- Commit to `main` only once by accident (issue 2) — branch first, every time.
- Delete a throwaway test entity *in the same PR* as the verification, not after
  committing it. The two-commit approach works, but I should've planned it.
- Read the source of truth (Spring docs) for `@Autowired` / `@Transactional`
  *before* using them in real code, not after. The test was fine, but I should
  not carry "I don't know what this annotation does" into `User`/`Team`.

## 2026-12-07 — Verify and fix DataSource auto-configuration exclusion (issue #26)

### What I did

`application.properties` excluded `DataSourceAutoConfiguration` while JPA clearly
needs a DataSource — was it load-bearing, stale, or silently broken? Verdict:
**stale and silently broken**.

Spring Boot 4 moved the class to
`org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration` (it now
ships in the `spring-boot-jdbc` jar), so the old name no longer exists on the
classpath. Spring's `checkExcludedClasses` only rejects exclusions it can find
(`ClassUtils.isPresent(...)`); an absent class is dropped with no error and no
log line — so the exclusion never applied, and Hikari connected to Postgres all
along.

Proved it in both directions: re-pointing the exclusion at the correct class
name failed with `NoSuchBeanDefinitionException: No qualifying bean of type 'javax.sql.DataSource'`
(exclusions work when named right), then removing the line went green again.
Added `dataSourceConnectsToPostgres()` because `contextLoads` can't catch this —
with no DataSource, JPA backs off quietly and the context still loads.

Commits: `b5526bd` (test), `9211361` (exclusion removed), `ffd815a` (README —
tests need Docker up). PR: #58.

### What went wrong

Tests suddenly failed with
`Unable to determine Dialect without JDBC metadata` and I briefly suspected my
own change. The Postgres container had stopped between sessions —
`docker compose ps` was empty; `docker compose up -d` fixed it. A real
infrastructure failure and an intentional red test look identical in the
output; check the container before re-reading stack traces.

### What I learned

- **The conclusion I came to:** application.properties referenced a class that
  Spring Boot 4 moved, so the exclusion was being ignored — it was removed, and
  the connection to the DB is now tested directly. Sharpened in three ways:
  it's a property value, not an import; the class was *moved*, not changed; and
  "ignored" is literal — Spring silently drops exclusions it can't find.
- **A config line that silently does nothing is worse than one that errors.**
  The only way to know was to test the mechanism: with the correct class name
  the DataSource bean disappears; with the stale name it was never excluded.

### What confused me / what I still don't understand

- Whether my read was plausible at all — I had the shape of it ("name changed
  in Boot 4 → exclusion ignored") but wasn't confident it was the real
  mechanism. It was, with the sharpenings above.

## 2026-12-08 — Restructure packages by feature/domain (issue #27)

### What I did

Moved the backend off the Initializr flat layout into feature/domain packages
per Plan.md section III: `PokemonDTO` went from `com.example.pocket_tamer.dto`
to `com.example.pocket_tamer.pokemon.dto` (package declaration updated, no
other line touched), and `config/`, `user/`, `team/` were created as
placeholders. Git can't track empty directories, so those three exist as
one-line `package-info.java` files — decided with the agent *before* the
commit, not after.

Commits: `e62347c` (move), `d9e8a1a` (glossary fix found by code review).
PR: #59.

Evidence: `mvnw compile` green, full suite `Tests run: 2, Failures: 0,
Errors: 0`, app boots against Postgres.

### What went wrong

Nothing broke — no test failures, no boot failure, no stack trace to record.
The one thing that went *wrong* was caught by the review, not by the build: I
wrote "controller, service and repository for **accounts**" in
`user/package-info.java`, and `docs/agents/domain.md` says to use the term as
defined in `GLOSSARY.md`, not a synonym. Fixed in `d9e8a1a`. It compiles
identically either way, which is exactly why a human review had to catch it.

### What I learned

- **Feature/domain beats flat layering for understanding and testing.** Every
  entity gets its own controller/service/repository because "it would be
  really troublesome for a person to understand if everything is in one
  place." It's easier to check that each feature works by itself and to find
  bugs in isolation. Known cost, stated up front: testing features that need
  injection from other entities gets harder.
- **The app class's location is the scanning root.** `@SpringBootApplication`
  is "the starting place" — every folder underneath it gets checked, which is
  why `PokemonDTO` could move two packages deeper with zero config changes,
  and why `PocketTamerApplication.java` stays in the root folder rather than
  moving into `config/`: the alternative is a longer annotation telling Spring
  where to search (`scanBasePackages`).
- **"Zero behavior change" is a claim backed by evidence, not by vibes.** The
  DTO only moved deeper in folders, no code changed, and the proof is the
  suite running green — same tests, same result, before and after.
- **Placeholders encode a decision that's already made.** The structure was
  decided in the plan, so `config/`, `user/`, `team/` exist now even though
  their classes don't — the code will fill slots that are already drawn.

### What confused me / what I still don't understand

- **Plan.md section III contradicts itself and I don't know what happens to
  the tree.** The tree (lines 68–74) draws flat layering; line 95 says
  feature/domain. We followed line 95 because it has more readability, but I
  don't know whether the tree gets edited, annotated, or left to rot. Needs a
  decision — a stale diagram is how the next session re-reads the wrong rule.
- **When does layering become feature/domain?** "I don't know when should the
  layering be changed into" — I can't yet name the threshold where flat
  packages stop being fine. Related: the placeholders are empty today, and I
  don't know what marks "time to fill them in."
- **Where the terminology rule actually lives.** I guessed the
  "accounts → Users" flag "problably comes from PLAN" — it doesn't; it comes
  from `GLOSSARY.md` via `docs/agents/domain.md:43` ("Don't drift to
  synonyms"). I didn't know the answer.
- **Whether cross-entity injection testing really gets worse.** My own
  argument for feature/domain included the caveat that "it can cause a little
  bit of problems when testing features that need injection from other
  entities." I believe it, but I haven't hit it yet — watch for it at the
  first Team ↔ User service interaction.

## 2026-12-09 — Introduce Liquibase with baseline changelog (issue #28)

### What I did

Made the schema reviewable: every schema change now ships as a changeset in a
file that goes through a PR, instead of Hibernate deciding DDL silently at
startup. Concretely — `spring-boot-starter-liquibase` in the pom, a master
changelog `db/changelog/db.changelog-master.yaml` that includes
`db.changelog-001-baseline.yaml`, and `spring.jpa.hibernate.ddl-auto` flipped
from `update` to `validate`. Liquibase now owns *creating* the schema;
Hibernate only *checks* it.

The baseline changeset is comment-only on purpose. Before writing it I ran
`docker exec pocket-tamer-db psql ... -c "\dt"` → "Did not find any
relations." — zero tables, so there is no existing schema to capture; the
changeset's job is to anchor the history so each later entity issue (#37, #42)
appends its own.

Evidence: fresh `docker compose down -v` → `up -d` → `java -jar` logged
`Running Changeset: db/changelog/db.changelog-001-baseline.yaml::001-baseline::pocket-tamer`,
`Run: 1 / Previously run: 0`, `Started PocketTamerApplication in 6.554
seconds`; a second start logged `Database is up to date, no changesets to
execute`; full suite `Tests run: 3, Failures: 0, Errors: 0`.

Two tests came out of it: `LiquibaseBaselineTests` (red first —
`PSQL ERROR: relation "databasechangelog" does not exist` — green once the
changelog existed) and `JdbcTestSupport`, extracted so both test classes stop
re-writing connection plumbing.

Commits: `99a8a18` (tooling), `cda3e9a` (review fixes), `f464a11` (helper),
`6fcc116` + `bf7e535` (README). PR: #60.

### What went wrong

Nothing broke in the build — no boot failure, no failing test after the first
intentional red. What went wrong was caught by review, not by Maven:

- I added the README paragraph about `down -v` under **Stop PostgreSQL**,
  where the reader has already decided to stop. The real situation it
  describes is "I already have a database and the app is re-applying
  migrations", so it belongs under **Run locally**. Moved in `bf7e535`.
- The README stack table said "Persistence | Spring Data JPA, PostgreSQL 16"
  and stayed silent about Liquibase — I had edited the same table's neighbourhood
  an hour earlier. Review caught it.
- The fresh-database acceptance criterion has no automated check; I verified
  it by hand instead. Written into #29's acceptance criteria rather than
  quietly dropped.

### What I learned

- **Ordering is the whole point, and I had the cause slightly wrong.** I said
  "if hibernate ran first it would drop the db and recreate it, losing
  everything" — that is not what happens. *Neither* `update` nor `validate`
  ever drops a table; both are non-destructive. What actually breaks if
  Hibernate runs first: with `update` (the old setting) Hibernate would
  silently `CREATE TABLE` before Liquibase sees the database, and the later
  `createTable` changesets would fail with *"relation already exists"* —
  schema that exists but no changeset documents. With `validate` and entities
  present, Hibernate would fail with *"missing table"* because the migrations
  haven't run yet. So the order protects **consistency and diagnosability**,
  not data.
- **`update` vs `validate`: I was half right.** My read: "update would only
  check if there is something new, validate would check every entity". Both
  check *every* entity against *every* table — the difference is what they do
  about a mismatch: `update` emits `ALTER TABLE`/`CREATE TABLE` to close it
  (silent, unreviewed, in the app's own voice), `validate` throws and refuses
  to start (loud, forcing the fix into a changeset). `update` is a writer,
  `validate` is a reader.
- **A `databasechangelog` row proves less than it looks like it proves.** It
  proves *this* database recorded *this* changeset as executed. It says
  nothing about whether the changesets apply to an *empty* database — which is
  why the fresh-volume check went into #29's CI criteria instead of being
  claimed by this test.
- **`databasechangeloglock` was the right answer for concurrency.** Liquibase
  takes a lock row before applying anything and releases it after, so two
  simultaneous starts cannot both apply the same changeset.
- **The baseline is a marker, not a snapshot.** With an empty schema there is
  nothing to capture; its value is that `001-baseline` is now the anchor every
  future changeset is ordered against.

### What confused me / what I still don't understand

- **Whether `ddl-auto` ever drops and recreates.** I asserted it twice
  ("would drop and recreate if the db was not the same", "possibly the
  ddl-auto would drop the db and recreate it") and it is wrong for the two
  modes we use. I need to read the actual table of `ddl-auto` values
  (`none`/`validate`/`update`/`create`/`create-drop`) — `create-drop` is
  probably where my "drops everything" belief comes from, and I've never used
  it.
- **Rollback: "I don't really know if there is a roll back."** Liquibase does
  support it — a `rollback:` block per changeset and a `liquibase rollback`
  command — and we defined *none*. For a comment-only baseline it doesn't
  matter; for the first real `createTable` I have to decide deliberately
  whether that changeset is reversible or whether we fix forward with a new
  changeset.
- **The YAML↔Java coupling (Q6): "I don't know."** The test hardcodes
  `001-baseline`/`pocket-tamer` because YAML cannot reference a Java constant;
  the protection is the test failing when either side drifts, documented by a
  comment above the constants.
- **The YAML trap (Q7): "I don't remember."** Bare `yes`, `no`, `on`, `off`
  and values with leading zeros are parsed as booleans/numbers by YAML 1.1 —
  a column named `on` must be quoted (`"on"`). That is the trap that will
  surface as a confusing startup parse error, not a compile error.
- **"Would clash with the migrations, because it's not documented" (Q4).**
  Direction is right; the precise mechanism is `validate` throwing
  *"missing/incorrect table"* at startup before any migration runs — and the
  recovery is either a changeset that adopts the stray table or
  `docker compose down -v` on a dev machine.

## 2026-12-10 — Add CI: run tests on push and PR (issue #29)

### What I did

Made the test suite run itself on every change: `.github/workflows/ci.yml`
runs `mvnw test` on every PR and every push to `main` (push limited to `main`
so a PR branch isn't tested twice). The tests are integration tests that need
Postgres at `localhost:5432/pocket_tamer`, so the job starts a
`postgres:16-alpine` service container with the same image and credentials as
`docker-compose.yml`. Also flipped `backend/mvnw` to mode `100755` so the
runner can execute `./mvnw` at all.

Why a service container over Testcontainers (the issue made me pick and say
why): zero test-code changes, and fresh *by construction* — every job gets a
new container with an empty data directory, so Liquibase must apply every
changeset from scratch on every run. What we gave up is recorded below. The
workflow-lint job was deferred to #61 to keep the diff to the acceptance
criteria.

Evidence: local `docker compose down -v` → `up -d` → `mvnw test` → `BUILD
SUCCESS, Tests run: 3, Failures: 0`, with Liquibase logging `Previously run:
0` for `001-baseline`; PR run 48620580569 green with the same `Previously
run: 0` line in its own log — the fresh-volume criterion #28 wrote down by
hand is now checked on every run.

Commits: `13c2c36` (workflow + exec bit), merge `1bc330d`. PR: #62.

### What went wrong

Nothing broke in the build — the suite was green first run, locally and in
CI. Two environment things went wrong instead, both verbatim:

- The fresh-DB seam failed before it started:
  `failed to connect to the docker API at npipe:////./pipe/dockerDesktopLinuxEngine ... the system cannot find the file specified`
  — Docker Desktop wasn't running. Started it, waited for `health: healthy`,
  re-ran. Same class of failure as #26's stopped container.
- The closing comment was dropped silently: the issue was already closed when
  `gh issue close 29 --comment` ran, which printed
  `! Issue japaxapa/FullStack_PokeAPI#29 (Add CI: run tests on push and PR) is already closed`
  and kept exit 0 — but the comment never posted (`comments: []` confirmed
  it). Re-posted with `gh issue comment 29`. The tracker doc warns about
  this exact behavior; I hit it anyway.

### What I learned

- **All current tests are integration tests, so CI must ship a database** —
  "the suite would fail" without one. There is no mocked-DB fallback; the
  workflow's `services:` block is part of the test setup, not decoration.
- **Where a missing database shows up is test setup, not test results** —
  the context (and the connection) is built before any test method runs, so
  a dead or unauthorized DB fails the whole class. The acceptance box that
  catches it is "Database available to tests".
- **Service container = fresh by construction; local runs prove nothing
  extra.** "The CI test will always start from scratch... the mvnw test will
  use the same database unless composed down so it gets nothing extra" — CI
  and local answer different questions: CI asks "does the schema build from
  zero", local asks "does the app still work against my existing DB".
- **The trade-off we accepted, in one line:** Testcontainers would let me
  check a fresh container start locally; with the service container "the
  only way to check the clean container is via CI". That's the price of the
  smaller diff — and it's recoverable later as its own issue.
- **Trigger choice is a granularity/time trade-off:** "the time used would
  be directly proportional to the number of commits, but with every push you
  can nit pick which commit broke." Per-commit bisection is real value we
  traded away to avoid duplicate runs; PR-level granularity is what's left.
- **Health check ≠ correct configuration:** `pg_isready` answering only
  proves "a query was made and had a response" — it doesn't prove the auth
  is right or that the app can log in. The tests themselves
  (`dataSourceConnectsToPostgres`, Liquibase applying changesets) are the
  actual proof; the health check only decides *when* Spring may try.
- **A zero-line diff can be load-bearing.** The `100644 → 100755` flip
  changes no content, but it changes what the runner can execute — file
  *mode* is part of what git tracks.

### What confused me / what I still don't understand

- **The mvnw mode flip (Q6): "I don't understand."** The two numbers are
  file modes: `100644` = regular file, `100755` = executable. On Linux the
  kernel only runs a script like `./mvnw` if the execute bit is set —
  without it the first CI step fails with `Permission denied` before Maven
  ever starts. Git stores the bit, but on Windows I never see it
  (`core.filemode` is false), which is why the change looks like nothing
  happened.

## 2026-12-11 — Reconcile Plan.md, README.md and GLOSSARY.md (issue #30)

### What I did

Made the three planning docs tell one story. The grilling decisions had been
written into `GLOSSARY.md` while `Plan.md` kept describing the pre-grilling
architecture, so the two disagreed in five separate places.

In `Plan.md`: cache "in PostgreSQL" → in-memory Caffeine; auth "JWT or Session"
→ form login + email with a session; the data model rewritten from
`User`/`Team(is_public)`/`TeamPokemon` + `PokemonCache` to
`users`/`team`/`team_pokemon` with surrogate `BIGINT` ids, `pokemon_api_id`
carrying no FK, and `UNIQUE (team_id, position)`; Spring Boot "3.x" →
"4.x (repo is on 4.2)". Section III's tree drew flat layering while line 95
directly below it said feature/domain — the tree now follows line 95 (it
matches what issue #27 actually built) and names the layering alternative as
the alternative, so neither reading is wrong.

Then: every `CONTEXT.md` reference repointed at `GLOSSARY.md` (README layout
and docs list, Plan.md checklist — both were dead links to a file that no
longer exists), GLOSSARY's H1 `# CONTEXT` → `# Glossary`, and a sweep for
whatever else still contradicted the glossary — `ability`/`move` in "PokeAPI
data to use", "automatic table creation" next to Liquibase owning the schema,
team sharing marked post-v1.

Commits: `cdd1af9` (main), `2f2a78b` (review fixes). No PR — committed to
`main`.

Evidence: full suite `Tests run: 3, Failures: 0, Errors: 0` before and after
(`mvnw test`, Postgres up); grep for `CONTEXT` across `*.md` now returns only
this history note's sibling in the log and the vendored skill file that defines
the rename rule.

### What went wrong

Nothing in the diff is executable, so no build broke. Both failures were caught
by the two-axis code review, not by Maven:

- **I created a new contradiction while removing old ones.** I wrote "Google
  OAuth2 login is deferred" into `Plan.md` while reconciling against a glossary
  whose *User* section says "Two login paths in the same filter chain: form
  login (email + password) and OAuth2 login (Google)". The fact itself is
  right — issue #41 is literally titled "(deferred)" — but the glossary is the
  source of truth and it had no such qualifier. Fixed by naming both paths,
  marking the deferral as *sequencing*, and attaching a `GLOSSARY.md → User`
  pointer instead of asserting the divergence flat.
- **The rename was one logical change scattered across files, and the scatter
  is why a file got missed.** `CONTEXT.md` → `GLOSSARY.md` touched
  `GLOSSARY.md`, `Plan.md` and `README.md`; `LEARNING_LOG.md:12,15` still said
  `CONTEXT` afterwards. Fixed in `2f2a78b` — the log now reads "`GLOSSARY.md`
  (then called `CONTEXT.md`)", keeping the history true without leaving a
  dangling filename.

The contradiction this issue was opened for, verbatim, for the record:

- `Plan.md: | 2 | PokeAPI response caching in PostgreSQL | …`
  vs `GLOSSARY.md (Cache): … Not a database table, not Redis — in-memory only.`
- `Plan.md` tree `│   │   ├── controller/      # REST endpoints`
  vs `Plan.md:95: **Backend package structure**: organize by **feature/domain**`

### What I learned

- **A database cache would buy us an index we don't need and complexity we'd
  pay everywhere.** "It would be more complex for the cache to be done in
  PostgreSQL, so we used the in memory cache since there is no need for
  instances of the pokemon" — and on the other side, "having the responses
  cached on the database it would be possible to index it and have a faster
  query". That trade is real: we gave up indexed lookups for simplicity, on a
  24h-TTL cache of one Pokémon's data. Right call for this project, and now
  it's a stated trade instead of an accident.
- **A constraint is a domain rule wearing SQL clothes.** `UNIQUE (team_id,
  position)` says "a slot holds one Pokémon"; `UNIQUE (team_id,
  pokemon_api_id)` would say "one Pikachu per team" — and "the idea is to be
  able to have multiples of pokemons in the team, so it should not be unique".
  Only one of those two is a fact about teams.
- **A column that can never be false is dead weight.** "All the teams are now
  public, so there is no need for a key to tell if it is or not public.
  sharing a team would create the url to show the team, not change it to be
  public or sharable." `is_public` was the pre-grilling design leaking through
  the plan; v1 sharing mints a URL, it doesn't flip a flag.
- **Only pay for a security property when the threat is real.** "The uuid
  random nature would make guessing entities close to impossible, but... since
  our teams are all public, there is no need to try to hide this info."
  Sequential `BIGINT` ids are enumerable and we are fine with that, because
  there is nothing behind them worth hiding. Unguessability is a privacy
  property, and we have no privacy requirement.
- **An FK to a cache table turns eviction into a failure, not a miss.** "Not
  having the entity that the fk points to would reject the query as an error.
  it owuld render nothing most likely the error boundary." Sharpened: Postgres
  won't let you delete a referenced row at all unless the FK says
  `ON DELETE CASCADE`/`SET NULL` — so the cache could never expire, or a
  routine TTL eviction would wipe or null the team's rows. The FK would have
  made a background cache policy load-bearing for team pages.
- **The cost of a stale doc lands on whoever trusts it.** "It would get
  contradictory information and not know what is the real idea of the project.
  So we fixed it. or it could try doing one way or another and always show that
  there is an inconsistency." That is the agent-facing version: a doc
  contradiction never fails a build, it forks the reader.

### What confused me / what I still don't understand

- **What breaks if we enforce one Pokémon per team (Q3): "I don't know what
  would break, you would need to put the constraint of unique..."** I had the
  *why* (duplicates must be allowed, so only `position` may be unique) but not
  the failure mode. The mechanism to study: the insert of a second Pikachu
  fails with `duplicate key value violates unique constraint`, which surfaces
  as `DataIntegrityViolationException` in the service and then, depending on
  the error handler, as a 400 or a 500 — so the team editor would reject a
  legal move with no message explaining which rule objected. Needs reading
  before #44: how a constraint violation propagates JPA → controller → error
  handler.
- **The domain.md rule for glossary divergence (Q7): "I don't know."** The
  rule is `docs/agents/domain.md` → *Flag ADR conflicts*: if your output
  contradicts the glossary (or an ADR), surface it explicitly rather than
  silently overriding. We have no `docs/adr/` yet, so the glossary is the thing
  to flag against — which is exactly what turned "OAuth2 deferred" from a flat
  assertion into a pointer. I guessed at where terminology rules come from
  once before (#27) and guessed wrong again in spirit: the rules live in
  `docs/agents/`, not in `Plan.md`.

## 2026-12-11 — Configure PokeAPI RestClient (issue #31)

### What I did

Gave the app one door to PokéAPI: `config/PokeApiRestClientConfig.java` exposes a
`RestClient` bean whose base URL comes from `pokeapi.base-url` in
`application.properties` (`https://pokeapi.co/api/v2/`), plus the underlying
`RestClient.Builder` as a bean. TDD: `PokeApiRestClientConfigTest` binds
`MockRestServiceServer` to the builder, expects `baseUrl + "pokemon/pikachu"`, and
proves requests resolve against the configured base URL. Why a property: "keep some
server information consolidated in one place... easy access to changes" — plus
relaxed binding lets an environment override `POKEAPI_BASE_URL` without code
changes.

Commits: `527e914` (feature), `82ffb44` (review fixes). PR: #63.

Evidence: full suite `Tests run: 4, Failures: 0, Errors: 0`.

### What went wrong

- First compile: `no suitable method found for bindTo(org.springframework.web.client.RestClient)`
  — `bindTo` accepts only `RestClient.Builder` / `RestTemplate`. Fixed by injecting
  the builder bean.
- Then: `Further request(s) expected leaving 1 unsatisfied expectation(s)` at
  `server.verify()`. A built client snapshots its request factory: the bean was
  built at startup with the *real* factory, and `bindTo` swaps the factory on the
  builder afterwards, which cannot retroactively change the already-built client —
  so the GET went to the real PokéAPI (one unintended live request) while the mock
  sat unused. Fixed by building the client from the bound builder.
- Review caught two things Maven couldn't: "PokeAPI" vs glossary "PokéAPI"
  (`docs/agents/domain.md`: don't drift to synonyms) and the hardcoded URL literal
  in the test — both fixed in `82ffb44`.

### What I learned

- **A built client snapshots its builder.** Mutating the builder after `build()`
  doesn't reach existing clients; the mock must be installed before the build.
- **The trailing-slash convention is load-bearing.** Verified against the real
  Spring 7.1.0 jars: base `.../v2` + relative `pokemon/pikachu` concatenates into
  `https://pokeapi.co/api/v2pokemon/pikachu` → 404 from PokéAPI. Base ending in
  `/` (our config) + relative not starting with `/` is the safe combination.
- **Single source of truth cuts both ways.** Reading `${pokeapi.base-url}` via
  `@Value` makes the test follow a deliberate property change instead of failing
  like a code bug — but since expectation and actual request derive from the same
  string, the test cannot catch a *malformed* property: both sides break
  identically and it stays green; the damage shows only as a live 404.
- **Caching is deliberately out of scope** ("it's a scope of a later issue"):
  #32 DTO → #33 endpoint → #34 errors → #35 `@EnableCaching` + `@Cacheable` on the
  service method. Until then the `@Cacheable` sitting on `PokemonDTO` is a no-op
  (a DTO is not a bean, and nothing enables caching) — the answer to "is the cache
  working as the api need it to?" is no, by design.

### What confused me / what I still don't understand

- **Why the first test version failed (Q3): "I forgot exactly what was the
  problem."** The mechanism is build-time capture of the request factory (What
  went wrong above): the test must build its client from the *bound* builder; the
  singleton bean cannot be intercepted after startup.
- **The builder-bean trade-off (Q4): "I don't know."** It buys the only seam
  `bindTo` accepts; it costs Spring Boot's auto-configured builder backing off
  app-wide (`@ConditionalOnMissingBean`), so any future autowire of
  `RestClient.Builder` by type silently gets the PokéAPI one and resolves relative
  URIs against pokeapi.co. Watch for it at the first non-PokéAPI client.
- **A second client built by hand (Q5): "I don't know."** It duplicates the URL
  literal (drift), escapes the test seam (`bindTo` only sees the builder bean),
  misses every policy later attached to the bean (headers, timeouts, cache), and
  quietly kills the "single door" goal this issue exists for.

## 2026-12-14 — PokemonDTO record and PokeAPI mapping (issue #32)

### What I did

Replaced the placeholder `pokemon/dto/PokemonDTO.java` (a class whose body was
`// call PokéAPI`, carrying a dead `@Cacheable(value = "pokemon", key = "#nameOrId")`)
with a record of exactly the four fields GLOSSARY.md allows us to display:
`id`, `name`, `types`, `spriteUrl`. The mapping from PokéAPI's `/pokemon` JSON
lives in a new `pokemon/client/PokemonResponseMapper` — the seam the future
`PokemonService` will call — with PokeAPI's nested wire shape mirrored by
private records *inside* the mapper, so it never leaks into the DTO we hand
clients.

TDD, one red→green slice each: fixture mapping → unknown/extra fields ignored →
sprite fallback (official-artwork, falling back to `front_default`) → then,
after code review measured that the mapper failed in *three different ways*
for the same concept ("response is missing a field"), four more slices
unifying failures behind one `InvalidPokemonResponseException` that names the
offending field in its message. The fixture is a trimmed real `GET /pokemon/25`
(350KB → 38KB: keeps id/name/types/sprites plus real extras like abilities,
stats, moves — which are exactly the "extra fields" the acceptance wants
ignored).

Commits: `b8a4124` (record + mapper + fixture), `e2eaf7b` / `30b845a` (review
fixes), `3a06b23` (exception unification). PR: #64.

Evidence: full suite `Tests run: 12, Failures: 0, Errors: 0`.

### What went wrong

- First compile: `package com.fasterxml.jackson.databind does not exist` —
  Spring Boot 4.2 ships **Jackson 3**, repackaged to `tools.jackson.databind`
  (annotations stayed at `com.fasterxml.jackson.annotation`).
- Then: `The method configure(DeserializationFeature, boolean) is undefined for
  the type ObjectMapper` — Jackson 3 made `ObjectMapper` immutable; config goes
  through `JsonMapper.builder().disable(...).build()`.
- Full suite: `PSQLException: Connection to localhost:5432 refused` — the
  `@SpringBootTest` tests need the compose Postgres; started Docker Desktop +
  `docker compose up -d`.
- The fixture was silently corrupted on save: PowerShell's
  `Set-Content -Encoding UTF8` wrote a UTF-8 BOM (`239 187 191`) onto the JSON;
  stripped it before Jackson ever saw the file.
- The design-level wrong (found by review, not by tests): missing `id` threw a
  clean error, missing `types`/`sprites` threw a raw `NullPointerException`, and
  missing `name` **silently produced `name=null`** — three behaviours for one
  concept. Fixed in `3a06b23`.

### What I learned

- **The DTO boundary is forced by GLOSSARY, not by habit (Q1):** Pokémon are
  never persisted — team slots store only `pokemon_api_id` — so this is a
  response DTO, and persisting Pokémon would ripple through the models and a
  whole lot of logic for no gain.
- **Annotations can't follow nested paths (Q2):** `types[].type.name` and
  `sprites.other.official-artwork.front_default` are not addressable with
  `@JsonProperty` — which is why the mapping lives in a mapper class and the
  wire shape in private records, instead of annotations on the DTO.
- **Validation must know which fields are *required* vs *optional-with-fallback*,
  and only our code knows that (Q3):** the knowledge that `types` is mandatory
  but `official-artwork` may be absent exists only in our mapper, so validation
  lives on our side of the boundary — a global Jackson switch can't express it.
- **A real trimmed fixture proves the shape is real (Q7):** a hand-written
  15-line JSON would only prove our *assumptions* about PokéAPI, not PokéAPI.

### What confused me / what I still don't understand

- **Why `id` threw but `name` went silent (Q5): "I am not certain, but it
  seems that the jackson takes a field as the primary identifier, and most
  commom is id."** Not the identifier — the *type*: `id` is primitive `long`
  and Jackson cannot put `null` into a primitive, so deserialization fails;
  `name` is a `String` (reference type) where `null` is legal, so it passed
  through untouched. The rule to remember: a primitive record component is
  implicitly required, a reference component is not.
- **What the blunt Jackson flag would have broken (Q3): "…with the new mapper
  you can do a fallback if the exact field that was chosen is not there…"**
  That sentence describes *today's* behaviour; the missed break is what
  `FAIL_ON_MISSING_CREATOR_PROPERTIES` would do — it's global, so it would also
  reject an absent `official-artwork` as a "missing required property", the
  fallback would never run, and every artwork-less Pokémon would fail to map.
  (Side finding: Jackson 3 already ignores unknown fields by default — verified
  by deleting our `.disable(...)` and watching the test stay green — so that
  line is intent-documentation, not load-bearing.)
- **What one exception type buys (Q4): "there is a possibility to have a more
  detailed error message, but the error presented is a generic error for
  recieving a null value. we are not checking for the nested property being
  null, only for the main property not being an object…"** The cost is stated
  correctly — we gave up per-field exception types and stop at the top level
  (nested `types[]` nulls still slip through; accepted as impossible from real
  PokéAPI until proven otherwise). What my answer missed is the gain: the
  caller only ever needs "this response is unusable" as **one catch point**,
  and the field name in the message keeps the detail — a hierarchy would be
  types for decisions nobody makes.
- **Dead `@Cacheable` (Q6): my answer said "the values are non existent in the
  pokeapi response, so it is needed to change the cache identifier."**
  Imprecise: `#nameOrId` is a SpEL key referencing a *method parameter that
  doesn't exist* on the annotated class (nothing to do with PokéAPI's payload),
  and a DTO isn't a Spring bean, so nothing ever proxied the annotation.
  Placement is wrong regardless: GLOSSARY puts `@Cacheable` on the service
  method that calls PokéAPI (#35).

## 2026-12-16 — GET /api/pokemon/{nameOrId} endpoint (issue #33)

### What I did

First real endpoint. `pokemon/PokemonController` binds `{nameOrId}` and
delegates — no business logic — to a new `pokemon/PokemonService`, the only
code that calls PokéAPI: it asks the `RestClient` bean configured in #31 for
`pokemon/{nameOrId}` and hands the raw JSON to the #32 `PokemonResponseMapper`,
which returns the four-field `PokemonDTO`. The mapper became a `@Component`
so the service can inject it; `pokemon/package-info.java` was added to match
`config/`, `team/`, `user/`.

Two test seams, agreed before writing them: `PokemonControllerTest`
(`@SpringBootTest` + MockMvc, whole path controller → service → client →
mapper, only the outbound call mocked, cases by name and by id) and
`PokemonServiceTest` (no Spring context, plain `RestClient` +
`MockRestServiceServer`, cases: mapped DTO / `nameOrId` passed through /
unusable payload refused). The endpoint test supplies its own `@Primary`
`RestClient` built from a `MockRestServiceServer`-bound builder, because the
application's client bean is already built when the context starts.

Two-axis code review (Standards / Spec) found no correctness defect, but did
flag the duplicated fixture and the missing service-layer test.

Commits: `54d2cb2` (controller + service), `e40ad2e` (endpoint test),
`86c0172` (review fix: shared fixture), `3e4fd5d` (service test). PR: #65.
Evidence: full suite `Tests run: 17, Failures: 0, Errors: 0`.

### What went wrong

- Design-level wrong found by review, not by tests: the endpoint test had its
  own copy of the Pikachu payload while
  `src/test/resources/pokemon/pikachu.json` already existed (the fixture #32
  asserts against). Fixed in `86c0172` — same class of finding as #32's
  three failure modes for one concept.
- The `@DependsOn` experiment (Q4), verbatim: I deleted
  `@DependsOn("pokeApiServer")` and ran the test. The context still started —
  no bean error — and both tests failed only on the last line,
  `pokeApiServer.verify()`:
  `Further request(s) expected leaving 1 unsatisfied expectation(s).` /
  `0 request(s) executed.` Every `status().isOk()` and `jsonPath` assertion
  *passed*, because the service had silently gone out to the real pokeapi.co
  and come back with a real 200 — our fixture is a trimmed real response, so
  live data satisfied the assertions too. Restored the annotation; suite back
  to 17 green.
- Tooling, not code:
  - `mvnw` reported exit code 1 while surefire said
    `Tests run: 17, Failures: 0 ... BUILD SUCCESS` — PowerShell's
    `NativeCommandError` on the Mockito agent's stderr. Re-ran with
    `> log 2>&1` and read `$LASTEXITCODE` for the real result.
  - `git rev-parse --abbrev-ref @{u}` → parser error
    (`Operator '=' ausente após a chave no literal de hash`): PowerShell reads
    `@{` as a hashtable literal. Quote it.
  - `gh issue list --jq '[.[] | ...]'` → `unknown arguments [...]`: PowerShell
    splits the jq expression on spaces. Quote it.

### What I learned

- **The cache sits on the service, keyed by the slug (Q1/Q2):** *"keep … the
  cache in the service with the business rules"*, *"identify the caching with
  the slug it calls"*. That is GLOSSARY → Cache: `@Cacheable` goes on
  `PokemonService.getPokemon` with `#nameOrId` as the key, because that is the
  method that actually calls PokéAPI — #35.
- **Binding the builder before building the client is the whole trick (Q3):**
  *"create the first instance of the client and later be able to mock the
  build"*. `MockRestServiceServer.bindTo(builder)` installs the fake request
  factory on the builder, so every client built after it is mocked; the
  application's client is built at context start, which is why the test has to
  build its own.
- **Scope discipline (Q6):** *"there is an issue to treat it later on an
  error boundary"* — #34 owns 404/503, so #33 ships the happy path on purpose.
- **Two tests, two jobs (Q7):** the endpoint test checks that the route and
  the JSON contract are wired end to end; the service test checks the fetch
  itself.

### What confused me / what I still don't understand

- **Q1 — "keep the http calls in the controller … it would be better to
  create an endpoint that would do everything"** — inverted for this
  codebase: the HTTP call lives in `PokemonService`, and Plan.md §III puts it
  there on purpose (`PokemonService.java # no repository: Pokémon are never
  persisted`). The controller only binds the path variable. Concretely, if
  `@Cacheable` sat on the controller method, `PokemonControllerTest` would
  become cache-order-dependent: a cached hit means no outbound request, so
  `pokeApiServer.verify()` fails for a reason unrelated to the code under
  test. And "one endpoint that would do everything" would put transport, cache
  and HTTP status in one class — the file #34 and #35 would then both have to
  edit.
- **Q2 — right on placement and key; the part not covered:** if the fetch
  lived in the controller, the MockMvc test would be the *only* coverage of
  it, and #35 could only be verified through HTTP.
- **Q3 — mechanism described, cost unstated:** the trade-off accepted is a
  second `@Primary` `RestClient` plus a string-literal `@DependsOn` — hidden
  coupling and a context that dies if the bean is renamed — bought to keep
  production code untouched (no `@Lazy` added just to make a test possible).
- **Q4 — "possibly would not compile"**: it would not. `@DependsOn` takes a
  `String`, so a renamed bean compiles fine and blows up at context startup
  instead. Deleting `@DependsOn` is worse than a clean failure — see the
  experiment above: the test fails *away from the mock*, against the real
  PokéAPI, and only `verify()` notices.
- **Q5 — "there would be a problem with the caching … specifications made
  on plan"**: yes, GLOSSARY → Cache. The concrete symptom nobody would catch:
  `.trim().toLowerCase()` merges `"Pikachu"` and `"pikachu"` into one key, no
  test sends mixed case, so CI stays green while the cache silently stops
  obeying *"we do not normalize"*.
- **Q6 — the chain the answer didn't state:** PokéAPI 404 →
  `RestClient.retrieve()` throws `HttpClientErrorException$NotFound` (a
  `RestClientException`) → there is no `@ControllerAdvice` yet → nothing
  handles it → the container turns the unhandled exception into a 500. That is
  the gap #34 closes.
- **Q7 — "neither will check … if there is a problem in how it was called"**:
  `PokemonServiceTest` does exactly that —
  `expect(requestTo(BASE_URL + "pokemon/25"))` plus `verify()` asserts the
  URL. What neither checks: the cache (#35), the error paths (#34), and
  whether live PokéAPI still matches our fixture.

## 2026-12-21 — Error handling for the search endpoint (issue #34)

### What I did

Closed the gap #33 documented (LEARNING_LOG Q6): with no error boundary,
PokéAPI's 404 and any transport failure escaped as unhandled exceptions and
the container answered 500. New `web/PokeApiErrorAdvice`
(`@RestControllerAdvice`, plus `package-info.java` to match the other
packages) translates at the HTTP boundary: `HttpClientErrorException.NotFound`
→ our 404; `ResourceAccessException` + `HttpServerErrorException` on **one**
handler → our 503 — both RFC 7807 `ProblemDetail` bodies
(`application/problem+json`, with `type`/`status`/`title`/`detail` all
asserted). Anything it doesn't know still falls through to the default 500
catch-all, deliberately.

Because "timeout → 503" can't fire without a timeout, `PokeApiRestClientConfig`
now bounds the client: 5s connect (on the JDK `HttpClient` — Spring 7's
`JdkClientHttpRequestFactory` lost `setConnectTimeout`, checked with `javap`)
and 10s read (on the factory).

Test seam agreed up front: HTTP boundary only — `PokemonControllerTest` +3
tests (404 path, `SocketTimeoutException` path, upstream-5xx path), each
asserting status, content type and the full problem-detail body. No config
test: no public getter, and reflection would couple to Spring's internals.

Two-axis code review found one real gap — upstream 5xx fell through to a bare
500, fixed in `96d33a2` — plus assertion/javadoc nits (`2caefe5`).

Commits: `158a31a` (advice + red→green tests), `008c82e` (timeouts),
`2caefe5` (review fixes), `96d33a2` (5xx → 503). PR: #66.
Evidence: full suite `Tests run: 20, Failures: 0, Errors: 0`.

### What went wrong

- First 503 test didn't compile, verbatim:
  `PokemonControllerTest.java:[113,43] incompatible types: org.springframework.web.client.ResourceAccessException cannot be converted to java.io.IOException`
  — `MockRestResponseCreators.withException(...)` takes an `IOException`.
  Turned out more faithful: a real timeout is a checked
  `SocketTimeoutException` that RestClient wraps, so the test throws what
  production throws.
- Red run, verbatim (both paths):
  `jakarta.servlet.ServletException: Request processing failed: org.springframework.web.client.HttpClientErrorException$NotFound: 404 Not Found: [no body]`
  and `... ResourceAccessException: I/O error ... Read timed out` — in
  MockMvc an unhandled exception doesn't become a 500 response, it throws
  out of `perform()`.
- `gh issue list --jq '[.[] | "#\(.number) \(.title)"]'` →
  `unknown argument "\(.title)]"` — third time PowerShell split the jq
  expression on spaces (same gotcha as #33); dropped `--jq` and read raw JSON.
- Inserting the 5xx test failed with `Found 3 matches for oldString` —
  every test ends in the same `verify(); } /**` shape; anchored on the
  unique `$.detail` assertion instead.

### What I learned

- **A generic catch masks the specific error** (Q4): catching all 4xx would
  answer "Pokémon not found" for a 400 — our own broken request — hiding
  the bug behind a plausible answer. `NotFound` only, because that status
  is genuinely PokéAPI's answer.
- **Different mechanisms, one client meaning** (Q5): timeout/refused and
  upstream 5xx fail differently, but for the caller both mean "no usable
  answer" — one handler, one body, one status.
- **No configured timeout means waiting forever** (Q2): the client had no
  connect or read bound at all, so a hung PokéAPI would hang the request —
  the handler alone would never fire.
- **A mocked seam answers instantly** (Q6): with the transport mocked the
  response is immediate — which is exactly why the timeout can't be
  observed there.

### What confused me / what I still don't understand

- **Q1 — the exact chain, and the name of the missing piece:** I said "no
  checking for errors" and guessed "middleware or try-catch". I couldn't
  state the mechanics: `retrieve()` doesn't return the error, it **throws**
  `HttpClientErrorException$NotFound`; Spring looks for a matching
  `@ExceptionHandler`, none exists, `DispatcherServlet` rethrows, the
  container turns that into the 500. My "try-catch" guess was the right
  shape — `@RestControllerAdvice` *is* that try-catch, kept out of the
  controller — but I didn't know the annotation or the resolution order.
- **Q2 — I answered about production, not the tests:** I said it would
  "keep on waiting endlessly or wait until a set timeout that exists as
  default config". There is no default — that's why the constants exist.
  The point I missed: the suite would stay **green**, 20/20, because the
  mocked seam cannot see config. This change is verified by review, not by
  tests; that's the accepted trade-off of the seam.
- **Q3 — the cost half:** I gave the gain ("the controller not having any
  rules") but "the error handling will be the same" only restates the
  mechanism. The accepted cost: the advice matches on exception type alone
  and cannot know which controller threw — when a second controller lands,
  its own 404 will answer "Pokémon not found" until we scope or refine it.
- **Q5 — why 503 and not 502:** I restated the choice but didn't justify
  the status. 502 Bad Gateway is proxy vocabulary — we're the application,
  not a proxy; 503 is the app-level "my dependency is unavailable, retry
  later" signal clients already back off on.
- **Q6 — the two rejected tests:** I had the core ("mocked → instant
  answer → need the real call") but not why we didn't do it: reflection on
  `JdkClientHttpRequestFactory` is impossible anyway (no public getters)
  and would couple the test to Spring's internals; a real slow server costs
  real seconds and timing flakiness. Left standing: config verified by
  review only.

## 2026-12-22 — Caching: @EnableCaching + @Cacheable (issue #35)

### What I did

Turned on the cache `application.properties` had been configuring into
nothing. `spring.cache.type=caffeine` plus `spring.cache.caffeine.spec`
(500 entries / 24h TTL) only decide *which store* to build; without
`@EnableCaching` nothing reads a `@Cacheable` — and, measured rather than
assumed, no `CacheManager` bean exists to inject at all.
`PokemonService.getPokemon`, the only method that calls PokéAPI, now carries
`@Cacheable(cacheNames = CACHE_NAME, key = "#nameOrId")`: the key is the name
or id exactly as the client sent it, no normalization (GLOSSARY.md → Cache).

Three tests in the new `PokemonServiceCachingTest`, each mutation-checked
instead of taken on trust: an `AtomicInteger` counts upstream calls (two
lookups of the same name → 1 request); a second test declares two
expectations, so a normalization merging `"pikachu"`/`"Pikachu"` fails the
verify; a third reads the Caffeine spec **off the cache**
(`getMaximum() == 500`, `expireAfterWrite` present) rather than re-reading
the property file it came from.

Caching is context-wide state, so `PokemonControllerTest` clears it in
`@BeforeEach` — otherwise a cached hit leaves its upstream expectations
unsatisfied and the test fails for a reason unrelated to what it tests. The
mock-PokéAPI seam moved out of that class into
`support/MockedPokeApiConfiguration` so both Spring tests share it, and the
fixture reader that had been copy-pasted into four test classes became
`support/TestFixtures`.

Two-axis code review (Standards / Spec) found no acceptance gap, but flagged
the duplicated fixture reader, the `"pokemon"` magic literal, and a Javadoc
claim that the spec was proven when no test proved it — fixed in `d5dd9ea`.

Commits: `c3a32cf` (enable + cacheable + caching tests), `d5dd9ea` (review
fixes), `11a1705` (duplicate import). PR: #67.
Evidence: full suite `Tests run: 23, Failures: 0, Errors: 0` (was 20), total
12.755 s across three Spring contexts.

### What went wrong

- First compile of the spec test, verbatim:
  `PokemonServiceCachingTest.java:[112,42] cannot find symbol — symbol: method estimatedMaximumSize() location: interface com.github.benmanes.caffeine.cache.Cache<java.lang.Object,java.lang.Object>`
  — an API Caffeine doesn't have. Second attempt:
  `symbol: method getMaximumSize() location: interface com.github.benmanes.caffeine.cache.Policy.Eviction<java.lang.Object,java.lang.Object>`
  — it is `getMaximum()`. Checked with `javap` against `caffeine-3.3.1.jar`
  instead of guessing a third time.
- Mutation run (delete `@EnableCaching`), verbatim:
  `UnsatisfiedDependencyException: ... field 'cacheManager': No qualifying bean of type 'org.springframework.cache.CacheManager' available`
  — the test dies at wiring, before any assertion, so the counter never gets
  to report anything. Red, but the message doesn't say "caching is off".
- Mutation run (delete the spec line): `Tests run: 3, Failures: 1` — the
  proof that `caffeineSpecFromApplicationPropertiesIsApplied` isn't
  decorative.
- My own review-fix commit shipped
  `import static ...TestFixtures.readFixture;` **twice** in
  `PokemonControllerTest`. Java compiles duplicate imports, so the suite
  stayed green; caught by grepping the file, removed in `11a1705`.
- Rewriting `application.properties` with `Set-Content` during the mutation
  added a trailing newline — `git diff` exposed it as
  `\ No newline at end of file` against a file I had said was untouched.
  `git checkout --` restored it (and the removed spec line with it).
- `git commit -F - <<'MSG'` →
  `Especificação de arquivo ausente após o operador de redirecionamento` /
  `Token '<' reservado para uso futuro`: PowerShell has no heredoc. The
  message went to a temp file and `git commit -F <file>` instead.
- `gh issue view 35 --json state,title --jq '.state + " | " + .title'` →
  `accepts 1 arg(s), received 3` — PowerShell splitting the jq expression
  again (third time), dropped `--jq` and read the raw JSON.

### What I learned

- **The property picks the store, the annotation switches on the mechanism**
  (Q1): `spring.cache.*` says *what* to build; `@EnableCaching` installs the
  interceptor that reads `@Cacheable` and evaluates its `key`. My guess —
  "enables the customization of caching keys on the method" — pointed at the
  right area but missed that the two are separate halves: without the
  annotation there isn't even a `CacheManager` bean to configure.
- **With one parameter the explicit key changes nothing** (Q2): Spring's
  default `SimpleKeyGenerator` returns the single argument itself, so
  `#nameOrId` and the default agree — deleting the SpEL would not fail a
  single test we own. It is intent made explicit, and it becomes load-bearing
  the day a second parameter appears or the parameter is renamed (loudly, at
  the first request).
- **Placement decides who gets the cache** (Q3): on `PokemonService`, the
  single door to PokéAPI, every current and future caller is covered; on one
  controller method only that route would be. The order-dependent `verify()`
  failure I associated with controller placement happened anyway at service
  placement — placement doesn't remove that hazard, the cache clear does.
- **24h TTL is the price of fair-use compliance** (Q4): PokéAPI's policy is
  the reason the cache exists, species data almost never changes, and we
  display four fields — so staleness is accepted. "Time-based only" governs
  `src/main`, where no `@CacheEvict` lives; the `.clear()` in tests is
  isolation of shared context state, the same job `pokeApiServer.reset()`
  already does.
- **The mock can fail the call before your assertion runs** (Q7):
  `ExpectedCount.once()` throws `No more calls expected.` from inside the
  second `getPokemon` — the test still fails when caching is broken, but with
  the mock's message instead of
  `upstream calls for two lookups of the same name`. That is why the counter
  is `manyTimes()`: count every request, let the assertion judge.

### What confused me / what I still don't understand

- **Q1 — the piece I couldn't name:** I said the annotation "may be more
  specific on where and how it activates the caching". It is not about
  *where* — placement is `@Cacheable`'s job — it is *whether*: no
  `@EnableCaching`, no interceptor, no `CacheManager`. Config and annotation
  are two halves that both have to be present.
- **Q2 — what I feared was wrong:** I thought the key would collapse so that
  "the calling would always get the same cache", every Pokémon sharing one
  entry. The default generator keys on *all* arguments, so entries stay
  separate; what is lost without `key =` is documentation, not correctness.
  And no test catches its removal — that gap is real and accepted.
- **Q3 — right instinct, wrong consequence:** "the controller is just the
  http request" is the separation argument, but I couldn't state the cost.
  The client would see no difference at all (same DTO either way); the
  difference is coverage — one route vs every caller — plus GLOSSARY putting
  the rule on the service.
- **Q5 — two reasons, I gave one fuzzy one:** I said "there was no way to
  call the method". Precisely: (1) nothing enabled caching, so no annotation
  was ever read; (2) `PokemonDTO` is a record, not a bean, so nothing ever
  proxied it. Either alone is fatal — and (2) is why fixing only (1) would
  not have helped.
- **Q6 — `@DependsOn`, still open:** I had the two-instance idea (one
  always-connected client, one mocked) but not why order is load-bearing. The
  `RestClient` bean is *built* at context start and captures its request
  factory then; `bindTo` only affects builders, so binding must precede the
  build. Delete `@DependsOn` and the client can be built first, capture the
  real factory and silently talk to live pokeapi.co — the #33 experiment
  where every assertion passed and only `verify()` noticed.
- **Q7 — I reasoned about a retry that doesn't exist:** I said "there is a
  retry to fetch on a failure of the request". Nothing here retries; the two
  calls are two independent client requests, and the second is served from
  memory. The real question was *who* reports a failure — the mock's count
  or our assertion.
