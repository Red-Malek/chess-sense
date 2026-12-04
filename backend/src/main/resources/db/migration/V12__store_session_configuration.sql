-- A training session remembers the configuration it was created with (filters), next to
-- requested_position_count (V3). NULL / no rows = the filter was open ("all").
ALTER TABLE training_sessions
    ADD COLUMN difficulty_filter VARCHAR(20),
    ADD COLUMN game_phase_filter VARCHAR(20);

ALTER TABLE training_sessions
    ADD CONSTRAINT ck_sessions_difficulty_filter
        CHECK (difficulty_filter IS NULL OR difficulty_filter IN ('EASY', 'INTERMEDIATE', 'ADVANCED')),
    ADD CONSTRAINT ck_sessions_phase_filter
        CHECK (game_phase_filter IS NULL OR game_phase_filter IN ('OPENING', 'MIDDLEGAME', 'ENDGAME'));

-- Category filter of a session (several categories match with OR). Deleting a category only
-- removes it from stored filters; the session and its positions are unaffected.
CREATE TABLE training_session_categories (
    training_session_id BIGINT NOT NULL REFERENCES training_sessions (id) ON DELETE CASCADE,
    category_id         BIGINT NOT NULL REFERENCES categories (id) ON DELETE CASCADE,
    PRIMARY KEY (training_session_id, category_id)
);

CREATE INDEX ix_training_session_categories_category ON training_session_categories (category_id);
