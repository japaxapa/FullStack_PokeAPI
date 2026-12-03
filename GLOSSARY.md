# CONTEXT

Shared vocabulary for this project. When code, docs, or conversation mention
one of these terms, this is what it means.

---

## User

A person who owns one or more teams. Authenticates via email+password and/or
Google OAuth2.

- **Email:** unique, the account identifier. Both password registration and
  Google login resolve to a User by email. If a Google login returns an email
  that already exists locally, the existing User is logged in (accounts are
  matched by email, not duplicated).
- **Password:** stored as a BCrypt hash, never plaintext. Users who only ever
  logged in via Google may have no password set.
- **Auth:** Spring Security. Two login paths in the same filter chain:
  form login (email + password) and OAuth2 login (Google). Google users are
  auto-created on first login if no local User with that email exists.
- **Owns** zero or more Teams (one-to-many).
- Deleting a User **cascades** and deletes their Teams.
- No profile fields beyond email in v1 (no avatar, no bio, no display name).

## Team

A named collection of up to six Pokémon, owned by exactly one User.

- **Owner:** exactly one User. A Team cannot exist without an owner.
- **Name:** human-readable. Defaults to an auto-generated name
  ("Team #1", "Team #2", … per user) if the client doesn't supply one.
- **Members:** 0–6 Pokémon, referenced by PokéAPI id. **Duplicates allowed**
  (a team may contain Pikachu twice). Order is meaningful — a team is an
  ordered list, not a set.
- **Visibility:** public read, owner-only write. Any client can `GET` any
  team; only the owner can `POST`/`PUT`/`DELETE`. There is no "private team"
  concept in v1.
- **Storage:** a join table `team_pokemon(team_id, pokemon_api_id, position)`.
  The `position` column (0–5) preserves order. Pokémon data itself is not
  stored — it's fetched from PokéAPI (and cached) by `pokemon_api_id`.
- **Validation:** the service layer rejects adding a 7th member. The DB has no
  hard cap (enforcing "≤ 6" in SQL is awkward and not worth it).

## Pokémon

A **species-level** entry fetched on demand from [PokéAPI](https://pokeapi.co/)
(e.g. "pikachu", id 25). We do **not** persist Pokémon in our database.

- No leveling, no moves, no IVs/EVs, no "instance" state.
- No concept of "owning" a Pokémon. A Team simply *references* species by
  their PokéAPI id or name.
- We only keep the fields we actually display: name, types, sprite URL, id.
  Everything else in PokéAPI's response is ignored.
- Nicknames are **not** supported. (Decided: flavor only, not worth the schema.)

## Cache

A **local in-memory cache** (Caffeine, via Spring Cache) that stores PokéAPI
responses keyed by Pokémon name or id.

- **Why it exists:** PokéAPI's fair-use policy requires local caching.
  Hitting it on every request would get us rate-limited or banned.
- **Key:** the Pokémon name or id as passed to the service method
  (`"pikachu"` and `25` are separate keys — we do not normalize).
- **TTL:** long (24h+). Species data almost never changes.
- **Where:** implemented as `@Cacheable` on the service method that calls
  PokéAPI. Not a database table, not Redis — in-memory only.
- **Invalidation:** time-based only. No manual eviction in v1.