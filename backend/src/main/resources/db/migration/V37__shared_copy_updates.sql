ALTER TABLE sharing.card_content
    ADD COLUMN update_fingerprint text,
    ADD COLUMN artwork_key text,
    ADD COLUMN details_image_key text;

UPDATE sharing.card_content c SET
    artwork_key = images.front,
    details_image_key = images.details
FROM (
    SELECT campaign, content,
        max(encode(sha256(bytes), 'hex')) FILTER (WHERE role = 'FRONT') AS front,
        max(encode(sha256(bytes), 'hex')) FILTER (WHERE role = 'DETAILS') AS details
    FROM sharing.card_artwork WHERE variant = 'DISPLAY' GROUP BY campaign, content
) images WHERE c.campaign = images.campaign AND c.id = images.content;

CREATE INDEX shared_card_event_history ON sharing.card_event(campaign, card, id);

CREATE TABLE sharing.copy_update (
    campaign uuid NOT NULL REFERENCES campaigns.campaign(id) ON DELETE CASCADE,
    operation uuid NOT NULL,
    intent text NOT NULL,
    PRIMARY KEY (campaign, operation)
);
