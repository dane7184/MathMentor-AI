-- Password reset and e-mail address verification.

-- When the user proved the address is theirs; null until then.
ALTER TABLE users
    ADD COLUMN email_verified_at timestamptz;

-- Single-use tokens sent by e-mail. As with refresh tokens, only a SHA-256 hash is stored.
CREATE TABLE email_tokens (
    id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    purpose    text        NOT NULL,
    token_hash text        NOT NULL,
    expires_at timestamptz NOT NULL,
    used_at    timestamptz,
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT email_tokens_token_hash_key UNIQUE (token_hash),
    CONSTRAINT email_tokens_purpose_check CHECK (purpose IN ('PASSWORD_RESET', 'EMAIL_VERIFICATION'))
);
CREATE INDEX email_tokens_user_id_purpose_idx ON email_tokens (user_id, purpose);
