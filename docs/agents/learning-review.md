# Learning review: closing an issue

How a finished issue becomes evidence that you understood it. Every issue body
ends with a `## Done` section that points here.

## 1. Close-out comment (every issue)

Post this as the closing comment right after the PR merges:

```markdown
**What I did**
- <1-3 bullets: the change, in your own words>

PR: #<number>
Commit: <hash>
```

That single comment is the handoff packet: intent (issue body) + diff (PR) +
acceptance criteria, all reachable from one link.

## 2. Questionnaire + LEARNING_LOG (non-trivial issues)

Paste this prompt to your external AI agent together with the PR link:

```text
Here is a finished change for my learning project:
- Issue: <link>
- PR: <link>

Do two things:

1. Generate a comprehension questionnaire: 5-8 questions testing whether I
   actually understand what this change does and WHY it was done this way
   (not what - why). Include at least one "what would break if..." question
   and one question about a trade-off we made.

2. Wait for my answers. Then draft a LEARNING_LOG.md entry in the project's
   format (What I did / What I didn't understand / What went wrong / What I
   learned), using MY answers as the source for the "didn't understand" and
   "learned" sections. Do not invent confusion I did not express.

Format the entry as markdown, ready to commit.
```

## Rules that still apply (Plan.md section VIII)

- Write the same day — memory fades in 48 hours.
- Record confusion, not just success.
- Record errors verbatim — actual exception, actual SQL, actual stack trace.
- Link to the commit — every entry references a commit hash.
- Review weekly — repeated confusions become a "concepts to study" list.
