# Mission: Backend, then Java, then AI

## Why
I want to become a backend developer, and PocketTamer is how I get there: today I
have close to none hands-on experience with backend, Java or AI, and the project
has to end up being work I can build and **explain myself** — in an interview and
in a code review — not just work that runs because an agent wrote it.

_(This "Why" is the agent's inference from "learn backend, java and ai in this
order of importance". Correct it in one sentence and this file gets rewritten — a
wrong mission steers every future lesson.)_

## Success looks like
- I can build a feature end to end — endpoint → service → repository → Liquibase
  changeset — without an agent writing it first, and say what each layer is for.
- I can answer "why does this rule live here and not in SQL?" from my own
  reasoning, not by recalling a doc back at someone.
- I can trace an exception from Postgres to the HTTP response and name what the
  client sees and why.
- I can read unfamiliar Spring/Java code: types, interfaces, records, generics,
  lambdas, annotations, nullability — without an agent translating it.
- (Later, much later) I can design an AI-assisted workflow deliberately instead
  of just prompting ad hoc.

## Constraints
- **Priority order is fixed: backend > Java > AI.** When a lesson must choose,
  backend wins; Java gets taught exactly where it blocks backend understanding;
  AI is last and does not get pulled forward.
- **Starting from close to zero**: assume no Java syntax fluency, no CS
  vocabulary, no prior server-side experience.
- **Teach against this repo.** Theory is only useful here if it explains
  PocketTamer's code, its issues, or its decisions. Abstract syllabus material
  is out.
- **Short lessons**, completable in one sitting — working memory is small.

## Out of scope
- Frontend / React for now (Plan.md week 3 is not the mission).
- Interview drill banks, algorithm puzzles, leetcode-style practice.
- Production concerns not yet relevant: Kubernetes, service meshes, multi-region.
- AI lessons before the backend and Java floors are solid.
