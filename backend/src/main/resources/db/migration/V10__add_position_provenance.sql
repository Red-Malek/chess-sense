-- Where a position comes from and how far its reference data has been verified.
-- Existing rows become 'manual' / UNVERIFIED: nothing claims a verification that did not happen.
ALTER TABLE positions
    ADD COLUMN source              VARCHAR(255) NOT NULL DEFAULT 'manual',
    ADD COLUMN source_url          VARCHAR(500),
    ADD COLUMN license             VARCHAR(255),
    ADD COLUMN verification_status VARCHAR(20)  NOT NULL DEFAULT 'UNVERIFIED',
    ADD COLUMN verification_notes  TEXT,
    ADD COLUMN engine_name         VARCHAR(100),
    ADD COLUMN engine_depth        INTEGER,
    ADD COLUMN engine_eval_cp      INTEGER,
    ADD COLUMN engine_mate         INTEGER,
    ADD COLUMN engine_pv           TEXT;

ALTER TABLE positions
    ADD CONSTRAINT ck_positions_verification
        CHECK (verification_status IN ('UNVERIFIED', 'ENGINE_CHECKED', 'HUMAN_APPROVED')),
    ADD CONSTRAINT ck_positions_engine_depth CHECK (engine_depth IS NULL OR engine_depth > 0),
    -- an engine score only makes sense together with the engine that produced it
    ADD CONSTRAINT ck_positions_engine_named
        CHECK ((engine_eval_cp IS NULL AND engine_mate IS NULL) OR engine_name IS NOT NULL);

CREATE INDEX ix_positions_verification ON positions (verification_status);
