-- Existing source and authored evidence remains untouched. Reference rows use
-- empty values for the original non-null snapshot columns.
ALTER TABLE preparation.item DROP CONSTRAINT item_origin_variant,
    ADD CONSTRAINT item_origin_variant CHECK (
        (origin_kind = 'source' AND capture IS NOT NULL AND authored_origin IS NULL) OR
        (origin_kind = 'authored' AND capture IS NULL AND authored_origin IS NOT NULL AND section IS NULL) OR
        (origin_kind = 'library' AND library_card IS NOT NULL AND NOT reviewed_link
            AND capture IS NULL AND authored_origin IS NULL AND captured_source IS NULL
            AND markdown = '' AND title = '' AND path = '' AND document_hash = '' AND content_hash = ''
            AND image IS NULL AND details_image IS NULL AND stats IS NULL)
    );
