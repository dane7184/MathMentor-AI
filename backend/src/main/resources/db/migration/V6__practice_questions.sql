-- What a practice question needs so that an answer can be checked by the math engine.
ALTER TABLE practice_questions
    -- The operation the question asks for: SOLVE, EXPAND, FACTOR, DIFFERENTIATE, INTEGRATE.
    ADD COLUMN operation   text NOT NULL DEFAULT 'SOLVE',
    ADD COLUMN variable    text NOT NULL DEFAULT 'x',
    -- What the student is asked to do, as a sentence.
    ADD COLUMN instruction text NOT NULL DEFAULT '';
ALTER TABLE practice_questions
    ALTER COLUMN operation DROP DEFAULT,
    ALTER COLUMN variable DROP DEFAULT,
    ALTER COLUMN instruction DROP DEFAULT;

ALTER TABLE practice_sets
    ADD CONSTRAINT practice_sets_topic_check CHECK (topic IN ('LINEAR_EQUATIONS', 'QUADRATIC_EQUATIONS',
        'EXPANDING', 'FACTORING', 'DERIVATIVES', 'INTEGRALS'));

-- Attempts are read per question, in order.
CREATE INDEX practice_attempts_question_id_created_at_idx ON practice_attempts (question_id, created_at);
DROP INDEX practice_attempts_question_id_idx;
