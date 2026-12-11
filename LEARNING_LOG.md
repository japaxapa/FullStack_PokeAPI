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