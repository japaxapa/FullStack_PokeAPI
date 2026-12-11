# Prior knowledge baseline: near-zero formal background, real hands-on contact

The user states they have "close to none experience" with backend, Java and AI,
and fixes the order of importance as **backend → Java → AI**. Recorded because it
sets the floor: teach from fundamentals, don't assume CS vocabulary or Java
syntax fluency, and don't spend a lesson establishing that a Spring Boot project
is a thing.

But the "none" deserves a qualifier, because `LEARNING_LOG.md` contradicts it —
this is evidence, not flattery. Across issues #1–#29 the user has personally
configured and debugged a real Spring Boot 4.2 / Java 25 project: datasource
auto-configuration exclusion (issue #26), `ddl-auto` vs Liquibase ownership
(#28), Docker/Postgres lifecycle, CI with a service container (#29), and the
feature/domain package restructure (#27). They can already state that annotations
are metadata and that `@Cacheable` works through a proxy, and they caught that
`@Data` on a JPA entity is a footgun.

So: **zero formal background, non-zero contact with the stack.** "Near zero"
describes the foundation, not the map.

**Implications for what to teach next.** The zone of proximal development is not
"what is a Spring Boot project" — it is *"how the pieces interact and how they
fail."* Two gaps were named outright in the issue #30 questionnaire and both sit
in that band:

- **Constraint violations end-to-end** (Q3: "I don't know what would break") —
  `duplicate key value violates unique constraint` → `DataIntegrityViolationException`
  → `HandlerExceptionResolver` → HTTP status → what the client renders. Teaches
  layering *and* stack traces in one move.
- **Where a rule or convention is written down** (Q7: "I don't know") — the
  `docs/agents/domain.md` rule for flagging a glossary divergence instead of
  asserting it. The cost was understood; the location of the rule was not.

Also established: the user distinguishes shape from mechanism on their own —
they correctly argued *why* duplicates must be allowed while not knowing what
the wrong constraint would do. Teach the mechanism; the reasoning is already
theirs.

See [lessons/0001-where-a-request-goes.html](../lessons/0001-where-a-request-goes.html),
which addresses the first gap.
