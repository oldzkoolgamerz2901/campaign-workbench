-- Pre-reference items and same-campaign archive imports have indistinguishable
-- provenance. Only an explicit review may turn those copies into memberships.
-- Their retained evidence cannot attest to the contents of a local revision.
ALTER TABLE preparation.item ADD COLUMN reviewed_link boolean NOT NULL DEFAULT false,
    ADD CONSTRAINT reviewed_membership CHECK (NOT reviewed_link OR library_card IS NOT NULL);
