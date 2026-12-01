-- What the math engine returns for a solution, beyond the answer itself.
ALTER TABLE solutions
    -- The problem as the engine read it, which can differ in form from what was typed.
    ADD COLUMN input_latex         text,
    -- The variable solved for or worked with; null when the operation has none.
    ADD COLUMN variable            text,
    -- How the result was independently checked, or why it could not be.
    ADD COLUMN verification_detail text;

-- What the engine did in a step ("Divide both sides by 2."). The existing explanation
-- column stays reserved for the tutor's longer explanation (Phase 5).
ALTER TABLE solution_steps
    ADD COLUMN description text NOT NULL DEFAULT '';
ALTER TABLE solution_steps
    ALTER COLUMN description DROP DEFAULT;
