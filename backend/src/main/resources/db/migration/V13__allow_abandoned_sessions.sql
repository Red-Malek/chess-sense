-- A player can end a session early (ABANDONED). Answers already given are kept and still
-- count in the progress statistics; no further answers are accepted for the session.
ALTER TABLE training_sessions
    DROP CONSTRAINT ck_sessions_status,
    ADD CONSTRAINT ck_sessions_status CHECK (status IN ('IN_PROGRESS', 'COMPLETED', 'ABANDONED'));
