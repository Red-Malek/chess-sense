-- Time the player spent on one position, in seconds (optional).
ALTER TABLE evaluations ADD COLUMN seconds_spent INTEGER;
ALTER TABLE evaluations
    ADD CONSTRAINT ck_evaluations_seconds CHECK (seconds_spent IS NULL OR seconds_spent >= 0);
