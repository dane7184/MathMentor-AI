-- Messages of a chat session need a definite order. Two messages written in the same
-- request can get the same created_at, so the order is stored explicitly.
ALTER TABLE chat_messages ADD COLUMN position integer;

UPDATE chat_messages m
SET position = numbered.position
FROM (SELECT id, row_number() OVER (PARTITION BY session_id ORDER BY created_at, id) AS position
      FROM chat_messages) AS numbered
WHERE m.id = numbered.id;

ALTER TABLE chat_messages
    ALTER COLUMN position SET NOT NULL,
    ADD CONSTRAINT chat_messages_position_check CHECK (position > 0),
    -- Also serves as the index on session_id.
    ADD CONSTRAINT chat_messages_session_id_position_key UNIQUE (session_id, position);

DROP INDEX chat_messages_session_id_created_at_idx;
