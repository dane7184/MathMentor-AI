# Database design

PostgreSQL 17. The schema is managed by Flyway migrations in
`backend/src/main/resources/db/migration`; Hibernate only validates against it.

## Current state

| Migration          | Contents                                                      |
| ------------------ | ------------------------------------------------------------- |
| `V1__baseline.sql` | Enables the `citext` extension (case-insensitive e-mail later) |

There are no application tables yet.

## Planned (Phase 3)

Entities: User, Problem, Solution, SolutionStep, ChatSession, ChatMessage, PracticeSet,
PracticeQuestion, PracticeAttempt.

Conventions the tables will follow:

- UUID primary keys (`gen_random_uuid()`).
- `created_at` / `updated_at` as `timestamptz`.
- Foreign keys with explicit `ON DELETE` behaviour, and an index on every foreign key.
- `CHECK` constraints or enums for status-like columns.
- `jsonb` for structured data that is read as a whole (e.g. concepts, formulas).

The table definitions and relationship diagram are added to this document together with
the migrations that create them.
