ALTER TABLE sharing.shared_card
    ADD COLUMN stats_revealed boolean NOT NULL DEFAULT false,
    ADD CONSTRAINT stats_require_revealed_back CHECK (NOT stats_revealed OR back_revealed);
