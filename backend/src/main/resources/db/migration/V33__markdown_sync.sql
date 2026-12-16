-- Original capture/hash remain immutable evidence for historical Writing archives.
-- Null means no trusted comparison has been established for this working card.
ALTER TABLE writing.source_association
    ADD COLUMN sync_version smallint,
    ADD COLUMN sync_source varchar(64),
    ADD COLUMN sync_card varchar(64),
    ADD CONSTRAINT complete_sync_baseline CHECK (
        num_nonnulls(sync_version, sync_source, sync_card) = 0 OR
        (num_nonnulls(sync_version, sync_source, sync_card) = 3 AND sync_version > 0
            AND sync_source ~ '^[a-f0-9]{64}$' AND sync_card ~ '^[a-f0-9]{64}$')
    );
