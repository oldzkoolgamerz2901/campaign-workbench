-- Existing and imported items keep their original, independent content.
-- The logical card belongs to Writing. Preparation owns the reference.
ALTER TABLE preparation.item ADD COLUMN library_card uuid;
ALTER TABLE preparation.item ADD CONSTRAINT whole_library_card
    CHECK (library_card IS NULL OR section IS NULL);
