UPDATE playthroughs.tabletop_workspace
SET revision = revision + 1,
    state = ((state::jsonb - 'pile1' - 'pile2') || jsonb_build_object(
        'revision', revision + 1,
        'sessionCards', (state::jsonb #> '{pile1,items}') ||
                        (state::jsonb #> '{pile2,items}') ||
                        (state::jsonb -> 'sessionCards'),
        'piles', '[]'::jsonb
    ))::text;
