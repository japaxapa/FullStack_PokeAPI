# LEARNING LOG

## 2026-12-02 — Initial setup (issues 1–5)

### What I built

This is the start of a project created to be able to run using opencode and an AI
model. The first part was configuring the project and folder structure: I split
the repo into `frontend/` and `backend/`, then created the backend config and files.

The restructure into a monorepo was deliberate. Some files are used by both sides
(README, CONTEXT, docker-compose), and there's a real need to keep frontend files
separate from backend files without losing the shared root.

Next I wrote `CONTEXT.md`, a simple vocabulary file defining the core terms (User,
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