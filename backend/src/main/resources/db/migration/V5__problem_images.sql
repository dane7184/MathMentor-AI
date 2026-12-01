-- Photos of problems that users upload to have them read as LaTeX.
-- The row describes the image; its bytes live in object storage under storage_key.
CREATE TABLE problem_images (
    id               uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id          uuid        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    storage_key      text        NOT NULL,
    content_type     text        NOT NULL,
    size_bytes       integer     NOT NULL,
    -- What the vision model read. Null when it found no mathematics in the image.
    recognized_latex text,
    -- Anything the model wants the user to double-check ("the exponent is hard to read").
    recognition_note text,
    created_at       timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT problem_images_storage_key_key UNIQUE (storage_key),
    CONSTRAINT problem_images_content_type_check
        CHECK (content_type IN ('image/png', 'image/jpeg', 'image/webp', 'image/gif')),
    CONSTRAINT problem_images_size_bytes_check CHECK (size_bytes > 0)
);
CREATE INDEX problem_images_user_id_created_at_idx ON problem_images (user_id, created_at DESC);

-- The image a problem was read from, if any. A problem outlives its image.
ALTER TABLE problems
    ADD COLUMN image_id uuid REFERENCES problem_images (id) ON DELETE SET NULL;
CREATE INDEX problems_image_id_idx ON problems (image_id);
