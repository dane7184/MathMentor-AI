-- Core domain tables: accounts, problems and their solutions, tutor chat, practice.
-- Conventions: UUID keys, timestamptz audit columns, explicit ON DELETE on every foreign
-- key, an index on every foreign key, CHECK constraints for status-like columns.

CREATE TABLE users (
    id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    email         citext      NOT NULL,
    password_hash text        NOT NULL,
    display_name  text        NOT NULL,
    role          text        NOT NULL DEFAULT 'STUDENT',
    created_at    timestamptz NOT NULL DEFAULT now(),
    updated_at    timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT users_email_key UNIQUE (email),
    CONSTRAINT users_role_check CHECK (role IN ('STUDENT', 'ADMIN')),
    CONSTRAINT users_display_name_check CHECK (length(btrim(display_name)) BETWEEN 1 AND 80)
);

-- Only a SHA-256 hash of each refresh token is stored; the token itself is never kept.
CREATE TABLE refresh_tokens (
    id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    token_hash text        NOT NULL,
    expires_at timestamptz NOT NULL,
    revoked_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT refresh_tokens_token_hash_key UNIQUE (token_hash)
);
CREATE INDEX refresh_tokens_user_id_idx ON refresh_tokens (user_id);

CREATE TABLE problems (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id     uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    title       text,
    input_latex text        NOT NULL,
    source      text        NOT NULL DEFAULT 'TYPED',
    topic       text,
    created_at  timestamptz NOT NULL DEFAULT now(),
    updated_at  timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT problems_source_check CHECK (source IN ('TYPED', 'IMAGE')),
    CONSTRAINT problems_input_latex_check CHECK (length(input_latex) BETWEEN 1 AND 4000)
);
CREATE INDEX problems_user_id_created_at_idx ON problems (user_id, created_at DESC);

CREATE TABLE solutions (
    id                 uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    problem_id         uuid        NOT NULL REFERENCES problems (id) ON DELETE CASCADE,
    operation          text        NOT NULL,
    status             text        NOT NULL DEFAULT 'PENDING',
    final_answer_latex text,
    verified           boolean     NOT NULL DEFAULT false,
    concepts           jsonb       NOT NULL DEFAULT '[]'::jsonb,
    error_message      text,
    created_at         timestamptz NOT NULL DEFAULT now(),
    updated_at         timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT solutions_status_check CHECK (status IN ('PENDING', 'COMPLETED', 'FAILED'))
);
CREATE INDEX solutions_problem_id_idx ON solutions (problem_id);

CREATE TABLE solution_steps (
    id               uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    solution_id      uuid        NOT NULL REFERENCES solutions (id) ON DELETE CASCADE,
    step_number      integer     NOT NULL,
    expression_latex text        NOT NULL,
    explanation      text,
    verified         boolean     NOT NULL DEFAULT false,
    created_at       timestamptz NOT NULL DEFAULT now(),
    -- Also serves as the index on solution_id.
    CONSTRAINT solution_steps_solution_id_step_number_key UNIQUE (solution_id, step_number),
    CONSTRAINT solution_steps_step_number_check CHECK (step_number > 0)
);

CREATE TABLE chat_sessions (
    id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    -- A conversation outlives the problem it started from.
    problem_id uuid        REFERENCES problems (id) ON DELETE SET NULL,
    title      text,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX chat_sessions_user_id_idx ON chat_sessions (user_id);
CREATE INDEX chat_sessions_problem_id_idx ON chat_sessions (problem_id);

CREATE TABLE chat_messages (
    id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    session_id uuid        NOT NULL REFERENCES chat_sessions (id) ON DELETE CASCADE,
    role       text        NOT NULL,
    content    text        NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT chat_messages_role_check CHECK (role IN ('USER', 'ASSISTANT'))
);
CREATE INDEX chat_messages_session_id_created_at_idx ON chat_messages (session_id, created_at);

CREATE TABLE practice_sets (
    id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    topic      text        NOT NULL,
    difficulty text        NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT practice_sets_difficulty_check CHECK (difficulty IN ('EASY', 'MEDIUM', 'HARD'))
);
CREATE INDEX practice_sets_user_id_idx ON practice_sets (user_id);

CREATE TABLE practice_questions (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    practice_set_id uuid        NOT NULL REFERENCES practice_sets (id) ON DELETE CASCADE,
    position        integer     NOT NULL,
    question_latex  text        NOT NULL,
    answer_latex    text        NOT NULL,
    created_at      timestamptz NOT NULL DEFAULT now(),
    -- Also serves as the index on practice_set_id.
    CONSTRAINT practice_questions_set_position_key UNIQUE (practice_set_id, position),
    CONSTRAINT practice_questions_position_check CHECK (position > 0)
);

CREATE TABLE practice_attempts (
    id           uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    question_id  uuid        NOT NULL REFERENCES practice_questions (id) ON DELETE CASCADE,
    user_id      uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    answer_latex text        NOT NULL,
    correct      boolean     NOT NULL,
    created_at   timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX practice_attempts_question_id_idx ON practice_attempts (question_id);
CREATE INDEX practice_attempts_user_id_created_at_idx ON practice_attempts (user_id, created_at DESC);
