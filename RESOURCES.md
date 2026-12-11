# Backend, Java and AI Resources

Order of importance: **backend > Java > AI** (see [MISSION.md](./MISSION.md)).
Knowledge for lessons is drawn from here, not from the agent's memory.

## Knowledge

### Backend — Spring (primary source, always first)

- [Spring Boot Reference](https://docs.spring.io/spring-boot/index.html)
  What Boot auto-configures and how to override it. Use for: every "why did Boot
  do this" question, properties, starters, actuator.
- [Spring Framework Reference](https://docs.spring.io/spring-framework/reference/index.html)
  The layer *under* Boot — IoC/DI, transactions, validation, web MVC. Use for:
  where `@Transactional`, `@Valid`, `@ExceptionHandler` actually come from.
- [Spring Web MVC — Exceptions](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-servlet/exceptionhandlers.html)
  The `HandlerExceptionResolver` chain and what happens to an unresolved
  exception. Use for: "what does the client see when this throws" — the gap
  recorded in [learning-records/0001](./learning-records/0001-prior-knowledge-baseline.md).
- [@ControllerAdvice / @ExceptionHandler](https://docs.spring.io/spring-framework/reference/web/webmvc/mvc-controller/ann-advice.html)
  Turning exceptions into HTTP responses. Use for: issue #34 (error handling).
- [Spring Data JPA Reference](https://docs.spring.io/spring-data/jpa/reference/)
  Repositories, query methods, and persistence exception translation via
  `@Repository`. Use for: issues #37 and #42 (entities + repositories).
- [Spring Security Reference](https://docs.spring.io/spring-security/reference/index.html)
  The filter chain, form login, OAuth2 login. Use for: phase 3 — #36, #39, #41.
- [Spring Guides](https://spring.io/guides/)
  Short official tutorials. Use for: a worked example *before* wading into the
  reference, when a concept is completely new.

### Java

- [dev.java/learn](https://dev.java/learn/)
  Oracle's current tutorials: first steps, the language, the JVM, organizing an
  application. Use for: the default starting point for any Java question.
- [The Java Tutorials (Oracle)](https://docs.oracle.com/javase/tutorial/)
  Still the clearest prose explanations of core language concepts — but written
  for JDK 8. Use for: *concepts*, never for current APIs.
- [Spring in Action, 6th ed. (Craig Walls)](https://www.manning.com/books/spring-in-action-sixth-edition)
  The standard narrative book on Spring. Covers the Boot 3 era — use it for
  concepts and mental models, not for version-specific API detail on Boot 4.2.

### AI (deliberately last — do not start here)

- [Anthropic: Building effective agents](https://www.anthropic.com/research/building-effective-agents)
  Workflows vs. agents, and when each pattern actually fits. Use for: designing
  anything agentic, once the backend floor exists.
- [Spring AI — Building effective agents](https://docs.spring.io/spring-ai/reference/api/effective-agents.html)
  The same patterns expressed for the Spring stack. Use for: the point where AI
  work meets this codebase.

## Wisdom (Communities)

- [r/SpringBoot](https://www.reddit.com/r/SpringBoot/)
  Spring-specific troubleshooting and design opinions. Use for: "is this normal?"
  questions once you can describe the behaviour precisely.
- [r/java](https://www.reddit.com/r/java/)
  Language and JVM discussion, more strictly moderated. Use for: language
  questions that aren't Spring-specific.
- [Stack Overflow](https://stackoverflow.com/)
  Search before asking; the answer to almost every beginner Spring error is
  already there with the exact stack trace.

_Community preference not yet confirmed with the user — see [NOTES.md](./NOTES.md)._

## Gaps

- No verified canonical link yet for *Effective Java* (Joshua Bloch) — add when
  a stable publisher page is found.
- No good primary source recorded for: PostgreSQL behaviour beyond what
  Liquibase/JPA docs imply, or for testing strategy beyond Spring's own testing
  reference. Both are needed later (issues #42, #44).
- No resource yet for reading stack traces deliberately — the single most useful
  backend skill for someone starting from zero. Candidate for a lesson, not yet
  sourced.
