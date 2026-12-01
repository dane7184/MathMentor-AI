-- Baseline migration. Domain tables (users, problems, solutions, ...) arrive in Phase 3.
-- citext gives case-insensitive text, used later for unique e-mail addresses.
CREATE EXTENSION IF NOT EXISTS citext;
