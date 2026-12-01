# Database design

PostgreSQL 17. The schema is managed by Flyway migrations in
`backend/src/main/resources/db/migration`; Hibernate only validates against it.

## Migrations

| Migration             | Contents                                                        |
| --------------------- | --------------------------------------------------------------- |
| `V1__baseline.sql`    | Enables the `citext` extension                                   |
| `V2__core_schema.sql` | All tables below                                                 |
| `V7__account_email.sql` | `email_tokens`, and `users.email_verified_at` |
| `V6__practice_questions.sql` | Adds `operation`, `variable`, `instruction` to `practice_questions`; a check on `practice_sets.topic` |
| `V5__problem_images.sql` | `problem_images`, and `problems.image_id` |
| `V4__chat_message_position.sql` | Adds `chat_messages.position` (explicit order within a session) |
| `V3__solution_engine_fields.sql` | Adds what the math engine returns: `solutions.input_latex`, `variable`, `verification_detail`; `solution_steps.description` |

## Conventions

- UUID primary keys (`gen_random_uuid()`).
- `created_at` on every table; `updated_at` on rows that can change. Both `timestamptz`.
- Every foreign key has explicit `ON DELETE` behaviour and an index.
- `CHECK` constraints for status-like columns; the matching Java enums are stored as text.
- `jsonb` for structured data that is read as a whole (`solutions.concepts`).

## Relationships

```
users ─┬─< refresh_tokens
       ├─< email_tokens
       ├─< problem_images ──< problems          (image_id is optional, SET NULL on delete)
       ├─< problems ─┬─< solutions ──< solution_steps
       │             └─< chat_sessions        (problem_id is optional, SET NULL on delete)
       ├─< chat_sessions ──< chat_messages
       ├─< practice_sets ──< practice_questions ──< practice_attempts
       └─< practice_attempts
```

Deleting a user deletes everything they own (`ON DELETE CASCADE` throughout). Two links
are set to null instead: `chat_sessions.problem_id` when its problem is deleted, so a
conversation outlives the problem it started from, and `problems.image_id` when its image
is deleted, so a problem outlives the photo it was read from.

## Tables

### In use

**`users`** — accounts.

| Column          | Type     | Notes                                               |
| --------------- | -------- | --------------------------------------------------- |
| `email`         | `citext` | Unique, case-insensitive. Stored lower-case.         |
| `password_hash` | `text`   | bcrypt                                               |
| `display_name`  | `text`   | 1–80 characters after trimming                       |
| `role`          | `text`   | `STUDENT` (default) or `ADMIN`                       |
| `email_verified_at` | `timestamptz` | When the user followed an e-mailed link; null until then |

**`refresh_tokens`** — one row per issued refresh token.

| Column       | Type          | Notes                                              |
| ------------ | ------------- | -------------------------------------------------- |
| `user_id`    | `uuid`        | → `users`, cascade                                  |
| `token_hash` | `text`        | Unique. SHA-256 of the token; the token is not kept |
| `expires_at` | `timestamptz` |                                                    |
| `revoked_at` | `timestamptz` | Null while the token is usable                      |

**`email_tokens`** — one row per link sent by e-mail. A new link of a kind replaces the
user's earlier ones.

| Column       | Type          | Notes                                              |
| ------------ | ------------- | -------------------------------------------------- |
| `user_id`    | `uuid`        | → `users`, cascade                                  |
| `purpose`    | `text`        | `PASSWORD_RESET` (valid one hour) or `EMAIL_VERIFICATION` (seven days) |
| `token_hash` | `text`        | Unique. SHA-256 of the token; the token is not kept |
| `expires_at` | `timestamptz` |                                                    |
| `used_at`    | `timestamptz` | Null until the link is followed; a link works once  |

**`problems`** — a problem a user entered.

| Column        | Type   | Notes                                                    |
| ------------- | ------ | -------------------------------------------------------- |
| `user_id`     | `uuid` | → `users`, cascade. Indexed with `created_at DESC`.       |
| `title`       | `text` | Optional                                                  |
| `input_latex` | `text` | 1–4000 characters                                         |
| `source`      | `text` | `TYPED` (default) or `IMAGE`                              |
| `image_id`    | `uuid` | → `problem_images`, optional; the photo the problem was read from |
| `topic`       | `text` | Named by the tutor when a solution is explained; null until then |

**`problem_images`** — an uploaded photo of a problem. The bytes are in object storage.

| Column             | Type      | Notes                                                   |
| ------------------ | --------- | ------------------------------------------------------- |
| `user_id`          | `uuid`    | → `users`, cascade                                       |
| `storage_key`      | `text`    | Unique. Where the bytes are, chosen by the server        |
| `content_type`     | `text`    | `image/png`, `image/jpeg`, `image/webp` or `image/gif`, from the file's signature |
| `size_bytes`       | `integer` |                                                         |
| `recognized_latex` | `text`    | What the vision model read; null if it found no mathematics |
| `recognition_note` | `text`    | What the model suggests double-checking; null if nothing |

**`solutions`** — the result of one math-engine operation on a problem. A problem can have
several (solved, factored, differentiated, ...).

| Column                | Type    | Notes                                                |
| --------------------- | ------- | ---------------------------------------------------- |
| `problem_id`          | `uuid`  | → `problems`, cascade                                 |
| `operation`           | `text`  | `SOLVE`, `SIMPLIFY`, `EXPAND`, `FACTOR`, `DIFFERENTIATE`, `INTEGRATE`, `EVALUATE` |
| `status`              | `text`  | `COMPLETED` today. `PENDING` and `FAILED` are reserved: solving is synchronous and a failed attempt is not stored. |
| `input_latex`         | `text`  | The problem as the engine read it                     |
| `variable`            | `text`  | Variable solved for or worked with; null if none      |
| `final_answer_latex`  | `text`  | The answer                                            |
| `verified`            | `boolean` | Whether the answer passed an independent check      |
| `verification_detail` | `text`  | How it was checked, or why it could not be            |
| `concepts`            | `jsonb` | Array of concept names, written by the tutor; empty until explained |
| `error_message`       | `text`  | Reserved with `FAILED`                                |

**`solution_steps`** — the ordered steps of a solution.

| Column             | Type      | Notes                                                |
| ------------------ | --------- | ---------------------------------------------------- |
| `solution_id`      | `uuid`    | → `solutions`, cascade                                |
| `step_number`      | `integer` | From 1; unique per solution                           |
| `description`      | `text`    | What the engine did ("Divide both sides by 2.")       |
| `expression_latex` | `text`    | The expression or equation reached                    |
| `verified`         | `boolean` | Whether this step was independently checked           |
| `explanation`      | `text`    | The tutor's explanation; null until the solution is explained |

**`chat_sessions`** — a conversation with the tutor.

| Column       | Type   | Notes                                                       |
| ------------ | ------ | ----------------------------------------------------------- |
| `user_id`    | `uuid` | → `users`, cascade                                           |
| `problem_id` | `uuid` | → `problems`, optional; set to null if the problem is deleted |
| `title`      | `text` | Given by the client, or taken from the first message         |

**`chat_messages`** — the messages of a session. Tool calls the model makes while
composing a reply are not stored, only the reply.

| Column       | Type      | Notes                                                    |
| ------------ | --------- | -------------------------------------------------------- |
| `session_id` | `uuid`    | → `chat_sessions`, cascade                                |
| `position`   | `integer` | Order within the session, from 1; unique per session      |
| `role`       | `text`    | `USER` or `ASSISTANT`                                     |
| `content`    | `text`    |                                                          |

**`practice_sets`** — a set of generated questions.

| Column       | Type   | Notes                                                        |
| ------------ | ------ | ------------------------------------------------------------ |
| `user_id`    | `uuid` | → `users`, cascade                                            |
| `topic`      | `text` | `LINEAR_EQUATIONS`, `QUADRATIC_EQUATIONS`, `EXPANDING`, `FACTORING`, `DERIVATIVES`, `INTEGRALS` |
| `difficulty` | `text` | `EASY`, `MEDIUM` or `HARD`                                    |

**`practice_questions`** — the ordered questions of a set.

| Column            | Type      | Notes                                                 |
| ----------------- | --------- | ----------------------------------------------------- |
| `practice_set_id` | `uuid`    | → `practice_sets`, cascade                             |
| `position`        | `integer` | From 1; unique per set                                 |
| `operation`       | `text`    | What the question asks for; decides how answers are marked |
| `variable`        | `text`    |                                                       |
| `instruction`     | `text`    | What the student is asked to do                        |
| `question_latex`  | `text`    |                                                       |
| `answer_latex`    | `text`    | The engine's verified answer. Never sent before it is revealed |

**`practice_attempts`** — one row per answer given.

| Column         | Type      | Notes                                                    |
| -------------- | --------- | -------------------------------------------------------- |
| `question_id`  | `uuid`    | → `practice_questions`, cascade. Indexed with `created_at` |
| `user_id`      | `uuid`    | → `users`, cascade                                        |
| `answer_latex` | `text`    | What the student entered                                  |
| `correct`      | `boolean` | The engine's verdict                                      |

## Notes

- **E-mail comparison.** `citext` makes the unique index case-insensitive, but a query
  parameter sent by JDBC is compared as plain text, which is case-sensitive. The
  application therefore lower-cases addresses before storing and before looking them up
  (`EmailAddress.normalize`).
- **Image files without rows.** Deleting a user cascades to `problem_images` rows but
  leaves the stored files. There is no clean-up job yet.
- **Expired refresh tokens** are deleted for a user when that user signs in. There is no
  scheduled clean-up, so tokens of users who never return stay until one is added.
