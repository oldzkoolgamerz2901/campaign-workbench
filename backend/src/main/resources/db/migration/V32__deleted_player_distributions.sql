-- A consumed operation survives permanent deletion of its card, including a Group claim.
ALTER TABLE sharing.distribution ALTER COLUMN card DROP NOT NULL;
